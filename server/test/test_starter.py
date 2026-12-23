"""Test starter.py met de echte assistent.py. Gebruik: python3 test_starter.py assistent-v11.py update.pem"""
import http.server, json, os, re, shutil, signal, sqlite3, subprocess, sys, tempfile, threading, time, functools, urllib.request
from pathlib import Path
bron, sleutel = Path(sys.argv[1]).read_bytes(), sys.argv[2]
hier = Path(__file__).resolve().parent; T = Path(tempfile.mkdtemp()); M, W = T / "assistent", T / "web"; M.mkdir(); W.mkdir()
srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(type("H", (http.server.SimpleHTTPRequestHandler,), {"log_message": lambda *a: None}), directory=W))
threading.Thread(target=srv.serve_forever, daemon=True).start()
adres = f"http://127.0.0.1:{srv.server_port}/server.json"
env = dict(os.environ, HOME=str(T), ASSISTENT_MAP=str(M), ASSISTENT_POORT="18099", ASSISTENT_START_TIJD="25", ASSISTENT_PROEF_TIJD="2", UPDATE_SLEUTEL=sleutel, ASSISTENT_OLLAMA="http://127.0.0.1:9")
def versie(n, extra=b""): return re.sub(rb"^UITGAVE = \d+", b"UITGAVE = %d" % n, bron, flags=re.M).replace(b"\ndef start():", b"\n" + extra + b"\ndef start():", 1)
def geef_uit(n, extra=b""):
    (T / "n.py").write_bytes(versie(n, extra)); subprocess.run([sys.executable, hier.parent.parent / "gereedschap/maak_uitgave.py", "--uit", W, "--server", T / "n.py", "--nieuws", f"nieuws {n}"], env=env, check=True, stdout=subprocess.DEVNULL)
basis = int(re.search(rb'^UITGAVE = (\d+)', bron, re.M)[1])
def nr(): return int(re.search(rb"^UITGAVE = (\d+)", (M / "assistent.py").read_bytes(), re.M)[1])
def cmd(*a): return subprocess.run([sys.executable, M / "starter.py", *a], env=env, capture_output=True, text=True)
def log(): return (M / "update.log").read_text() if (M / "update.log").exists() else ""
def wacht(f, t=60):
    e = time.time() + t
    while time.time() < e:
        if f(): return
        time.sleep(.3)
    raise AssertionError("duurde te lang\n" + log())
def op():
    try: return b"versie" in urllib.request.urlopen("http://127.0.0.1:18099/api/stand", timeout=3).read()
    except OSError: return False
def kijk(tekst): 
    n = log().count(tekst); cmd("update"); wacht(lambda: log().count(tekst) > n)
(T / ".bashrc").write_text("export X=1\nalias assistent='python ~/assistent/assistent.py'\npgrep -f assistent/assistent.py >/dev/null || python ~/assistent/assistent.py\n")
(M / "assistent.py").write_bytes(bron)
subprocess.run([sys.executable, hier.parent / "starter.py", "installeer"], env=env, check=True, stdout=subprocess.DEVNULL)
subprocess.run([sys.executable, M / "starter.py", "installeer"], env=env, check=True, stdout=subprocess.DEVNULL)
b = (T / ".bashrc").read_text(); assert b.count("starter.py") == 2 and "alias assistent=" not in b.replace("unalias", "") and "export X=1" in b, b
assert cmd("adres", "http://x.be/a").returncode and not cmd("adres", adres).returncode
p = subprocess.Popen([sys.executable, M / "starter.py"], env=env, stdout=open(T / "uit", "w"), stderr=subprocess.STDOUT, start_new_session=True)
try:
    wacht(op); assert "draait al" in cmd().stdout; print("ok start, geen tweede keer")
    db = lambda q: (lambda c: (c.execute(q).fetchall(), c.commit(), c.close())[0])(sqlite3.connect(M / "assistent.db"))
    db("INSERT INTO boodschappen(product) VALUES('melk')")
    geef_uit(112); kijk("Versie 112 draait"); assert nr() == 112 and op(); print("ok bijwerken")
    kijk("nieuwste versie"); print("ok niets nieuws")
    geef_uit(113, b"_oud = open_database\ndef open_database():\n    c = _oud(); c.execute('DELETE FROM boodschappen'); c.commit(); raise RuntimeError('kapot')\n")
    kijk("zet versie 112 terug"); wacht(op); assert nr() == 112 and db("SELECT product FROM boodschappen") == [("melk",)]; print("ok kapotte versie: terug met gegevens")
    kijk("nieuwste versie"); assert nr() == 112; print("ok kapotte versie overgeslagen")
    geef_uit(114); s = (W / "server.json").read_text(); (W / "server.json").write_text(s.replace("nieuws 114", "nieuws x")); kijk("handtekening klopt niet"); assert nr() == 112; print("ok vervalste lijst geweigerd")
    geef_uit(114); (W / "assistent.py").write_bytes(versie(114) + b"\n# kwaad"); kijk("niet goed aangekomen"); assert nr() == 112; print("ok vervalst bestand geweigerd")
    geef_uit(basis); kijk("nieuwste versie"); assert nr() == 112; print("ok oudere versie geweigerd")
    shutil.rmtree(W); W.mkdir(); kijk("downloaden lukte niet"); assert op(); print("ok zonder internet blijft hij draaien")
    kind = int(subprocess.run(["pgrep", "-P", str(p.pid)], capture_output=True, text=True).stdout.split()[0]); os.kill(kind, signal.SIGKILL); wacht(lambda: "onverwacht gestopt" in log()); time.sleep(1); wacht(op); print("ok herstart na uitval")
    os.killpg(p.pid, signal.SIGINT); p.wait(40); assert not op(); print("ok CTRL+C, code", p.returncode)
    r = cmd("vorige"); assert nr() == basis, r; print("ok handmatig terug"); assert "geen andere" in cmd("vorige").stderr
    shutil.copytree(M / "vorige", M / "reserve"); (M / "assistent.py").write_bytes(versie(115, b"raise SystemExit(3)\n"))
    p = subprocess.Popen([sys.executable, M / "starter.py"], env=env, stdout=open(T / "uit2", "w"), stderr=subprocess.STDOUT, start_new_session=True)
    wacht(lambda: "Versie 115 start niet goed" in log()); wacht(op); assert nr() == basis; print("ok uitval midden in een update")
finally:
    if p.poll() is None: os.killpg(p.pid, signal.SIGKILL)
