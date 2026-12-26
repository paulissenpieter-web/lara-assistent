# AGENTS.md — Spelregels & codeerstijl voor lara-assistent

## Projectoverzicht
Persoonlijke Nederlandse assistent:
- `app/`: Native Android-app (Java 17, AGP 8.13.2, `compileSdk`/`targetSdk` 36, `minSdk` 33, `arm64-v8a`).
- `server/assistent.py`: Lokale server + embedded web-UI (100% Python stdlib, SQLite, Ollama).
- `server/starter.py`: Watchdog + gesigneerde OTA-updater (Termux, OnePlus 10 Pro, 12 GB RAM).
- `gereedschap/`: `haal_model.sh` (Vosk small-nl 0.22), `maak_uitgave.py` (uitgave + RSA-sig), `check_overdracht.sh` (compacte handoff-output).
- `preview/` + root `package.json`: Alleen voor de AI Studio web-preview (poort 3000, nul npm-dependencies). Nooit meenemen in Android/Termux-releases.

## Harde grenzen (nooit breken)
1. **Geen nieuwe dependencies** zonder expliciete toestemming:
   - `server/` blijft 100% Python stdlib.
   - `app/` blijft pure Java 17 (geen Kotlin, Compose of AndroidX-UI) met alleen Vosk + JNA.
   - `app/src/main/assets/hologram/` blijft pure ES-modules zonder bundler.
   - `preview/` blijft pure Node.js 22 built-ins (geen `node_modules`).
2. **Geen geheimen of modellen committen**: `*.pem`, `*.jks`, `*.p12`, `sleutels/`, `app/src/main/assets/model/`.
3. **Contracten intact houden**:
   - `UITGAVE = <int>` (regel 76 in `server/assistent.py`) altijd ophogen bij server-release.
   - `versie.properties` (`code` monotoon oplopend, `naam`) ophogen bij app-release.
   - `GET /api/stand` moet altijd `"versie"` bevatten (healthcheck voor `starter.py` en `Server.zoek()`).
   - `POST /api/bericht` is niet-idempotent: geen automatische retries toevoegen.
   - Alleen whitelisted opdrachten in `Opdracht.KAN`; bellen blijft altijd `ACTION_DIAL`.
   - `Adres.isEigen()` en server `host_klopt()` mogen nooit publieke hosts toelaten over http.
4. **Geheugendiscipline (OnePlus 10 Pro, 12 GB RAM)**: nooit twee Ollama-modellen tegelijk laden (`geef_model_vrij(MODEL)` respecteren); `herstel_na_uitval()` blijft terugvallen op kleinste `MODEL` na een crash.
5. **Stabiele modules niet ongevraagd refactoren**: de budget-module (`budget_*` tabellen en functies in `server/assistent.py`, rond regel 11868–13700) is voorlopig af — alleen wijzigen op expliciet verzoek.
6. **Backwards-compatibiliteit**: nieuwe app↔server-functionaliteit achter capability-flags (`kan=...`) zodat oudere apps/servers blijven werken.
7. **Grote bestanden**: lees `server/assistent.py` (21k+ regels) NOOIT integraal; zoek gericht met `grep -n` op sectiekop of functienaam en lees alleen het nodige venster.

## Bindende codeerstijl
- **Taal**: Alles in natuurlijk Nederlands (bestandsnamen, klassen, methodes, variabelen, SQL-kolommen, comments, foutmeldingen). Alleen protocoltermen blijven Engels (`onCreate`, `do_GET`, `json`, `wav`, `id`, `uid`).
- **Java (`be.assistent.app`)**:
  - Flat package, kleine klassen met één duidelijke verantwoordelijkheid, package-private als default, `final class` waar mogelijk.
  - Compacte stijl met vroege returns; commentaar legt het *waarom* uit, niet het *wat*.
  - Gebruikersfouten via `Server.Fout` (letterlijk getoond/voorgelezen); stille degradeerbare IO/JSON-fouten met kort `/* reden */`.
  - Instellingen uitsluitend via `Keuzes.java`.
- **Python (`server/`)**:
  - `snake_case` functies/variabelen, `UPPER_SNAKE_CASE` constanten, domein-specifieke Exceptions (`AIFout`, `AgendaFout`, `CloudFout`, `UpdateFout`, `Gestopt`).
  - Houd de genummerde sectiekoppen `# ---------------------------------------------------------------- N. Naam` intact.
  - Database-toegang altijd onder `db_slot` (`threading.RLock()`).
  - JSON-fouten als `{"fout": "..."}` met passende HTTP-status (alleen UI-stromen zoals `/api/verslag` en `/api/backup-terugzetten` gebruiken 200 met `"fout"`).
  - Atomaire bestandswrites (`os.replace`) voor state en updates.
- **Test- & controle-eisen**:
  - Pure Android-logica → voeg unit test toe in `app/src/test/java/be/assistent/app/KernTest.java`.
  - Wijziging aan `starter.py` → test met `python3 server/test/test_starter.py <assistent.py> <update.pem>`.
  - Bij elke Python-wijziging: `python3 -m py_compile server/assistent.py server/starter.py` (let op: `server/assistent.py` gebruikt Python 3.12+ f-string syntax / PEP 701 op o.a. regel 9614).
  - Bij wijziging aan `preview/`: `npm run lint && npm run build`.

## Branch- & releasestrategie
- Werk in korte feature-branches (`feat/...`, `fix/...`, `docs/...`, `collab/...`) en merge via Pull Request naar `main` met `.github/pull_request_template.md`.
- Houd AI Studio preview-bestanden (`preview/`, root `package.json`) bewust gescheiden van `app/` en `server/` (idealiter alleen op branch `collab/ai-setup` of buiten releases houden).
- Uitgaves blijven apart op branch `uitgave`. Gebruik bij voorkeur `.github/workflows/uitgave.yml` (handmatig te starten met `doel`: `server`, `app` of `beide` en GitHub Secrets `UPDATE_SLEUTEL_PEM`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_WACHTWOORD`) of lokaal `gereedschap/maak_uitgave.py`. Sleutels staan nooit in de repo of in AI-chats.

## Afwisselingsprotocol (2 AI's, laag tokenverbruik)
1. **Start**: lees eerst **alleen** `HANDOFF.md` (TL;DR eerst). Raadpleeg `AGENTS.md` / `DECISIONS.md` alleen als de taak erop raakt.
2. **Zoeken**: gebruik `grep -n` of `gereedschap/check_overdracht.sh` voordat je grote bestanden opent.
3. **Commits**: klein en testbaar, korte Nederlandse commit-boodschap met scope (bv. `Server: ...`, `App: ...`, `Docs: ...`).
4. **Afsluiting**: werk `HANDOFF.md` bij (TL;DR ≤ 15 regels) en voeg alleen bij een blijvende architectuurkeuze een punt toe aan `DECISIONS.md`.
