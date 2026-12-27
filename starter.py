#!/usr/bin/env python3
"""Starter van je assistent: start assistent.py, houdt hem in de gaten en werkt hem 's nachts bij.

Plaats: ~/assistent/starter.py (naast assistent.py), in Termux.
Installeren:   python ~/storage/downloads/starter.py installeer
Opdrachten:    assistent            starten
               assistent update     nu kijken of er een nieuwe versie is
               assistent vorige     terug naar de vorige versie
               andere woorden (sleutel, spraak, wachtwoord) gaan gewoon naar assistent.py
"""
import base64
import fcntl
import hashlib
import json
import os
import re
import shutil
import signal
import sqlite3
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from contextlib import closing
from datetime import datetime
from pathlib import Path

MAP = Path(os.environ.get("ASSISTENT_MAP", Path.home() / "assistent"))
CODE, DATABASE = MAP / "assistent.py", MAP / "assistent.db"
VORIGE, STAND, VLAG = MAP / "vorige", MAP / "update.json", MAP / "update-nu"
RESERVE = MAP / "reserve"    # bestaat enkel tijdens een update, tot de nieuwe versie bewezen werkt
POORT = int(os.environ.get("ASSISTENT_POORT", "8080"))
NACHT = range(3, 6)          # tussen 3 en 6 uur
MAX_GROOTTE = 20_000_000
BEKEND = ("assistent.py", "starter.py")
START_TIJD = int(os.environ.get("ASSISTENT_START_TIJD", "180"))   # seconden om op te starten
PROEF_TIJD = int(os.environ.get("ASSISTENT_PROEF_TIJD", "60"))    # zolang moet hij blijven draaien

# De openbare sleutel. Alleen wie de geheime sleutel heeft, kan een geldige update maken.
SLEUTEL_N = int("A25F1680489FB874166FF8CC9CD626C6B6BAA06EDB5E25D1BF5F0267001033B39DC60F7BEF5859A37EDC2EADEF91A293698021B9296C60B5B2FBB6D21AFB2CE288038019A5DF612B9E487B69A97F380CE7E7C2838D07E012606E6D9FCB90043BC43EB447F9A9FE073F274EB3408CF995D173DB2C857D4F274C2148C7687213EE67FBD314570DEBDCBA104C08A1C7BAE3735AF82BD82034B0DBD5540978DA0B5D3557A8B3333A61FCFCD8BE7FC079F6FA74DBACE56A161642687842C3D425A52A41FAA296EBDF20FC84BB3CF4A539BFD57A58077F81A4CEBDF621BA7DC4E761C9A9E21D05A23D4F7932BA3F4675025710258853AE5EAB0DA11C30571060C9BF5BEF320A12905FC61A7DF6FD53DD35CD297E67D654DA1CE7E4FD9A36FB8D13DD84A261D1F4377615B51644A5161858314AEEBDFA0E16C310FC8EEB1648DD1469E8117B43C12C15E8F4A3B29661C37D58570B3C4A302010956B5598D85C93DB769CF545EAD56B39F7CCB38237FEA5C71D5AEA538A39FBAD0DD784709B66619628CB", 16)
SLEUTEL_E = 65537


class UpdateFout(Exception):
    pass


def meld(tekst):
    regel = f"{datetime.now():%d/%m %H:%M} {tekst}"
    print("[starter] " + tekst, flush=True)
    logboek = MAP / "update.log"
    try:
        oud = logboek.read_text(encoding="utf-8").splitlines()[-300:] if logboek.exists() else []
        logboek.write_text("\n".join(oud + [regel]) + "\n", encoding="utf-8")
    except OSError:
        pass


def lees_stand():
    try:
        stand = json.loads(STAND.read_text(encoding="utf-8"))
        return stand if isinstance(stand, dict) else {}
    except (OSError, ValueError):
        return {}


def zet_stand(**nieuw):
    schrijf(STAND, json.dumps({**lees_stand(), **nieuw}, indent=1).encode())


def schrijf(pad, inhoud):
    """Eerst ernaast schrijven en dan wisselen: zo staat er nooit een half bestand."""
    tijdelijk = pad.with_name(pad.name + ".nieuw")
    with open(tijdelijk, "wb") as f:
        f.write(inhoud)
        f.flush()
        os.fsync(f.fileno())
    os.replace(tijdelijk, pad)


def uitgave_van(code):
    gevonden = re.search(rb"^UITGAVE\s*=\s*(\d+)", code, re.M)
    return int(gevonden[1]) if gevonden else 0


def huidige():
    return uitgave_van(CODE.read_bytes()) if CODE.exists() else 0


# ---------------------------------------------------------------- Ophalen en controleren


def veilig(link):
    u = urllib.parse.urlsplit(link)
    return u.scheme == "https" or (u.scheme == "http" and u.hostname == "127.0.0.1")


class AlleenVeilig(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not veilig(newurl):
            raise UpdateFout("onveilige doorverwijzing")
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def haal(link, maximum):
    if not veilig(link):
        raise UpdateFout("onveilige link")
    try:
        verzoek = urllib.request.Request(link, headers={"User-Agent": "assistent-starter", "Cache-Control": "no-cache"})
        with urllib.request.build_opener(AlleenVeilig).open(verzoek, timeout=60) as antwoord:
            inhoud = antwoord.read(maximum + 1)
    except (OSError, ValueError) as fout:
        raise UpdateFout(f"downloaden lukte niet ({fout})") from None
    if len(inhoud) > maximum:
        raise UpdateFout("de download is te groot")
    return inhoud


def handtekening_klopt(inhoud, handtekening):
    """RSA met SHA-256 (PKCS#1 v1.5), zonder extra pakketten."""
    grootte = (SLEUTEL_N.bit_length() + 7) // 8
    if len(handtekening) != grootte or int.from_bytes(handtekening, "big") >= SLEUTEL_N:
        return False
    gekregen = pow(int.from_bytes(handtekening, "big"), SLEUTEL_E, SLEUTEL_N).to_bytes(grootte, "big")
    kern = bytes.fromhex("3031300d060960864801650304020105000420") + hashlib.sha256(inhoud).digest()
    return gekregen == b"\x00\x01" + b"\xff" * (grootte - len(kern) - 3) + b"\x00" + kern


def zoek_update():
    """Geeft (uitgave, nieuws, {naam: inhoud}) van een nieuwere versie, of None."""
    stand = lees_stand()
    adres = stand.get("adres", "")
    if not adres:
        return None
    lijst = haal(adres, 100_000)
    try:
        handtekening = base64.b64decode(haal(adres + ".sig", 10_000), validate=False)
    except ValueError:
        handtekening = b""
    if not handtekening_klopt(lijst, handtekening):
        raise UpdateFout("de handtekening klopt niet, ik installeer niets")
    try:
        gegevens = json.loads(lijst)
        uitgave = int(gegevens["uitgave"])
        if uitgave <= huidige() or uitgave == stand.get("overslaan"):
            return None
        bestanden = {}
        for b in gegevens["bestanden"]:
            if b["naam"] not in BEKEND:
                raise UpdateFout("onbekend bestand in de update")
            inhoud = haal(urllib.parse.urljoin(adres, b["link"]), MAX_GROOTTE)
            if hashlib.sha256(inhoud).hexdigest() != b["sha256"]:
                raise UpdateFout(f"{b['naam']} is niet goed aangekomen")
            compile(inhoud, b["naam"], "exec")
            bestanden[b["naam"]] = inhoud
        if uitgave_van(bestanden["assistent.py"]) != uitgave:
            raise UpdateFout("het versienummer klopt niet")
        return uitgave, str(gegevens.get("nieuws", "")), bestanden
    except (KeyError, TypeError, ValueError, SyntaxError) as fout:
        raise UpdateFout(f"de update is onleesbaar ({fout})") from None


# ---------------------------------------------------------------- Starten en stoppen


def start_kind():
    return subprocess.Popen([sys.executable, str(CODE)], cwd=MAP)


def stop_kind(kind):
    if kind.poll() is None:
        kind.send_signal(signal.SIGINT)  # zoals CTRL + C, zodat hij netjes afsluit
        try:
            kind.wait(30)
        except subprocess.TimeoutExpired:
            kind.kill()
            kind.wait()


def antwoordt():
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{POORT}/api/stand", timeout=5) as antwoord:
            return "versie" in json.load(antwoord)
    except (OSError, ValueError):
        return False


def is_gezond(kind):
    """Start hij, antwoordt hij, en blijft hij even draaien?"""
    tot = time.time() + START_TIJD
    while not antwoordt():
        if kind.poll() is not None or time.time() > tot:
            return False
        time.sleep(1)
    tot = time.time() + PROEF_TIJD
    while time.time() < tot:
        if kind.poll() is not None:
            return False
        time.sleep(1)
    return kind.poll() is None and antwoordt()


def kopieer_database(van, naar):
    with closing(sqlite3.connect(van)) as a, closing(sqlite3.connect(naar)) as b:
        a.backup(b)


def bewaar_reserve():
    """De huidige code en gegevens opzij zetten."""
    nieuw = MAP / "reserve.nieuw"
    shutil.rmtree(nieuw, ignore_errors=True)
    shutil.rmtree(RESERVE, ignore_errors=True)
    nieuw.mkdir()
    for naam in BEKEND:
        if (MAP / naam).exists():
            shutil.copy2(MAP / naam, nieuw / naam)
    if DATABASE.exists():
        kopieer_database(DATABASE, nieuw / "assistent.db")
    nieuw.rename(RESERVE)


def zet_terug(map_, ook_gegevens):
    for naam in BEKEND:
        if (map_ / naam).exists():
            schrijf(MAP / naam, (map_ / naam).read_bytes())
    if ook_gegevens and (map_ / "assistent.db").exists():
        for einde in ("-wal", "-shm"):
            Path(str(DATABASE) + einde).unlink(missing_ok=True)
        schrijf(DATABASE, (map_ / "assistent.db").read_bytes())


def keur(kind, nieuws=""):
    """Kijkt of de pas geinstalleerde versie werkt. Zo niet, dan komt de reserve terug."""
    uitgave = huidige()
    if is_gezond(kind):
        shutil.rmtree(VORIGE, ignore_errors=True)
        RESERVE.rename(VORIGE)
        meld(f"Versie {uitgave} draait. {nieuws}".strip())
        return kind
    oud = uitgave_van((RESERVE / "assistent.py").read_bytes())
    meld(f"Versie {uitgave} start niet goed. Ik zet versie {oud} terug, met je gegevens van net ervoor.")
    stop_kind(kind)
    zet_terug(RESERVE, True)
    zet_stand(overslaan=uitgave)
    shutil.rmtree(RESERVE, ignore_errors=True)
    return start_kind()


def werk_bij(kind):
    """Zoekt en installeert een update. Geeft het proces terug dat daarna draait."""
    try:
        update = zoek_update()
    except UpdateFout as fout:
        meld(f"Update niet gelukt: {fout}.")
        return kind
    if not update:
        meld(f"Je hebt de nieuwste versie ({huidige()})." if lees_stand().get("adres") else "Automatische updates zijn nog niet ingesteld.")
        return kind
    uitgave, nieuws, bestanden = update
    meld(f"Versie {uitgave} wordt geïnstalleerd...")
    stop_kind(kind)
    try:
        bewaar_reserve()
        for naam, inhoud in bestanden.items():
            schrijf(MAP / naam, inhoud)
    except (OSError, sqlite3.Error) as fout:
        meld(f"Installeren lukte niet ({fout}). De huidige versie blijft.")
        if RESERVE.exists():
            zet_terug(RESERVE, False)
            shutil.rmtree(RESERVE, ignore_errors=True)
        return start_kind()
    return keur(start_kind(), nieuws)


def rustig():
    """Niet bijwerken terwijl de assistent gebruikt wordt."""
    laatst = 0
    for naam in ("assistent.db", "assistent.db-wal"):
        if (MAP / naam).exists():
            laatst = max(laatst, (MAP / naam).stat().st_mtime)
    return time.time() - laatst > 900


def bewaak():
    """De hoofdlus."""
    VLAG.unlink(missing_ok=True)
    kind, gestart, vallen = start_kind(), time.time(), 0
    try:
        if RESERVE.exists():  # Termux viel uit tijdens een update
            if (RESERVE / "assistent.py").exists() and uitgave_van((RESERVE / "assistent.py").read_bytes()) != huidige():
                kind, gestart = keur(kind), time.time()
            else:
                shutil.rmtree(RESERVE, ignore_errors=True)
        while True:
            time.sleep(2)
            if kind.poll() is not None:
                if kind.returncode == 0:
                    return
                vallen = vallen + 1 if time.time() - gestart < 120 else 1
                if vallen >= 5:
                    meld("De assistent stopt telkens. Kijk hierboven waarom. Terug naar de vorige versie kan met: assistent vorige")
                    return
                meld("De assistent is onverwacht gestopt. Ik start hem opnieuw.")
                time.sleep(min(60, 5 * vallen))
                kind, gestart = start_kind(), time.time()
            nu, stand = datetime.now(), lees_stand()
            if VLAG.exists():
                VLAG.unlink(missing_ok=True)
                kind, gestart = werk_bij(kind), time.time()
            elif stand.get("adres") and nu.hour in NACHT and stand.get("gekeken") != f"{nu:%Y-%m-%d}" and rustig():
                zet_stand(gekeken=f"{nu:%Y-%m-%d}")
                kind, gestart = werk_bij(kind), time.time()
    except KeyboardInterrupt:
        pass
    finally:
        stop_kind(kind)


# ---------------------------------------------------------------- Opdrachten


def installeer():
    MAP.mkdir(exist_ok=True)
    if Path(__file__).resolve() != (MAP / "starter.py").resolve():
        schrijf(MAP / "starter.py", Path(__file__).read_bytes())
    bashrc = Path.home() / ".bashrc"
    oud = bashrc.read_text(encoding="utf-8") if bashrc.exists() else ""
    if oud:
        (Path.home() / ".bashrc.voor-starter").write_text(oud, encoding="utf-8")
    regels, in_blok = [], False
    for regel in oud.splitlines():
        if regel == "# >>> assistent":
            in_blok = True
        elif regel == "# <<< assistent":
            in_blok = False
        elif not in_blok and not re.match(r"\s*alias assistent=", regel) and "assistent/assistent.py" not in regel:
            regels.append(regel)
    regels += ["# >>> assistent", "unalias assistent 2>/dev/null", 'assistent() { python ~/assistent/starter.py "$@"; }',
               "pgrep -f assistent/starter.py >/dev/null || assistent", "# <<< assistent"]
    bashrc.write_text("\n".join(regels) + "\n", encoding="utf-8")
    print("Gelukt! Sluit Termux met Exit in de melding en open het opnieuw. De assistent start dan vanzelf.")


def hoofd():
    opdracht = sys.argv[1] if len(sys.argv) > 1 else ""
    if opdracht == "installeer":
        installeer()
    elif opdracht == "adres" and len(sys.argv) > 2:
        if not veilig(sys.argv[2]):
            sys.exit("Dit moet een adres zijn dat met https begint.")
        zet_stand(adres=sys.argv[2])
        print("Bewaard. Kijk nu met: assistent update")
    elif opdracht == "update":
        if antwoordt():
            VLAG.touch()
            print("Ik kijk nu. Volg het in het venster waar de assistent draait.")
        else:
            print("Start eerst de assistent, en typ dit in een tweede venster.")
    elif opdracht == "vorige":
        if antwoordt():
            sys.exit("Stop eerst de assistent met CTRL + C en typ dit dan opnieuw.")
        slecht = huidige()
        if not (VORIGE / "assistent.py").exists() or uitgave_van((VORIGE / "assistent.py").read_bytes()) == slecht:
            sys.exit("Er is geen andere vorige versie bewaard.")
        zet_terug(VORIGE, False)
        zet_stand(overslaan=slecht)
        meld(f"Versie {huidige()} staat terug. Versie {slecht} wordt overgeslagen. Je gegevens zijn niet gewijzigd.")
    elif opdracht:
        os.execv(sys.executable, [sys.executable, str(CODE), *sys.argv[1:]])
    elif antwoordt():
        print("De assistent draait al.")
    else:
        # Slot: twee starters tegelijk zouden om dezelfde poort vechten.
        with open(MAP / "starter.slot", "w") as slot:
            try:
                fcntl.flock(slot, fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError:
                sys.exit("De assistent is al aan het starten.")
            bewaak()


if __name__ == "__main__":
    hoofd()
