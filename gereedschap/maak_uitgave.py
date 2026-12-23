#!/usr/bin/env python3
"""Maakt de map 'uitgave' met alles wat bij een nieuwe versie op GitHub hoort.

python3 maak_uitgave.py --uit uitgave [--apk app.apk --code 2 --naam 1.1] [--server assistent.py] --nieuws "..."
De geheime sleutel (update.pem) komt uit de omgeving: UPDATE_SLEUTEL = pad naar het bestand.
"""
import argparse, base64, hashlib, json, os, re, shutil, subprocess, sys
from pathlib import Path

p = argparse.ArgumentParser()
p.add_argument("--uit", type=Path, required=True); p.add_argument("--nieuws", default="")
p.add_argument("--apk", type=Path); p.add_argument("--code", type=int); p.add_argument("--naam")
p.add_argument("--server", type=Path)
a = p.parse_args()
a.uit.mkdir(parents=True, exist_ok=True)
sha = lambda b: hashlib.sha256(b).hexdigest()
if a.apk:
    if not (a.code and a.naam): sys.exit("Geef ook --code en --naam.")
    shutil.copy(a.apk, a.uit / "assistent.apk"); b = a.apk.read_bytes()
    (a.uit / "app.json").write_text(json.dumps({"code": a.code, "naam": a.naam, "apk": "assistent.apk", "sha256": sha(b), "grootte": len(b), "nieuws": a.nieuws}, ensure_ascii=False, indent=1))
if a.server:
    code = a.server.read_bytes(); starter = (Path(__file__).parent.parent / "server/starter.py").read_bytes()
    uitgave = re.search(rb"^UITGAVE\s*=\s*(\d+)", code, re.M)
    if not uitgave: sys.exit("UITGAVE = ... ontbreekt in assistent.py")
    for naam, b in (("assistent.py", code), ("starter.py", starter)): (a.uit / naam).write_bytes(b)
    lijst = json.dumps({"uitgave": int(uitgave[1]), "nieuws": a.nieuws, "bestanden": [{"naam": n, "link": n, "sha256": sha(b)} for n, b in (("assistent.py", code), ("starter.py", starter))]}, ensure_ascii=False, indent=1).encode()
    (a.uit / "server.json").write_bytes(lijst)
    h = subprocess.run(["openssl", "dgst", "-sha256", "-sign", os.environ["UPDATE_SLEUTEL"]], input=lijst, capture_output=True, check=True).stdout
    (a.uit / "server.json.sig").write_bytes(base64.b64encode(h) + b"\n")
print(*sorted(x.name for x in a.uit.iterdir()))
