# Assistent-app

Android-app voor de assistent, plus de starter voor de server in Termux.

- `app/`: de app (Java). `gereedschap/haal_model.sh` haalt eerst het luistermodel op.
- `server/starter.py`: start, bewaakt en werkt `assistent.py` bij. Test: `python3 server/test/test_starter.py assistent.py update.pem`
- `gereedschap/maak_uitgave.py`: maakt de bestanden voor een GitHub-uitgave.

Nieuwe versie: verhoog `code` en `naam` in `versie.properties`, zet de nieuwe `assistent.py` (met hogere `UITGAVE`) in `server/`. Bouw en onderteken de app buiten GitHub en zet alle bestanden uit de map `uitgave` in een nieuwe release. Elke release bevat app en server, want de toestellen lezen `releases/latest/download/`.
Terug naar een oudere app: bouw de oude code met een hoger nummer, want Android weigert lagere nummers.
De sleutels staan nooit in dit project.

Onderdelen van anderen: Vosk en het model small-nl 0.22 (Apache 2.0), JNA (Apache 2.0 of LGPL 2.1).
