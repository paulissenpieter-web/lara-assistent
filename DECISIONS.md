# DECISIONS.md — Vastgestelde architectuurkeuzes

Compact logboek van duurzame keuzes en waarom. Alleen aanvullen bij een echte architectuurwijziging.

## D1. Pure Python stdlib voor de lokale server (`server/assistent.py`)
- **Keuze**: Eén zelfstandig Python-bestand zonder pip-dependencies, inclusief embedded HTML/JS/CSS.
- **Waarom**: Betrouwbaar te draaien en atomair bij te werken in Termux op de OnePlus 10 Pro; minimale faalkansen.

## D2. Pure Java 17 Android-app + WebView-hybride
- **Keuze**: Flat package `be.assistent.app`, geen Kotlin/Compose/AndroidX-UI, alleen `vosk-android` + `jna`.
- **Waarom**: Kleine APK, vlotte en stabiele werking op Android 13+, terwijl de UI snel mee-evolueert via de serverpagina.

## D3. Lokaal-eerst & strikte privacy-scheiding (Lara vs. Barbara)
- **Keuze**: Eigen gegevens (agenda, budget, berichten, geheugen) gaan uitsluitend via **Lara** (lokaal Ollama-model op de telefoon; interne modussleutel blijft `"aurora"` voor compatibiliteit met bestaande databases en oudere apps); algemene vragen mogen via **Barbara** (online). Staat "Opzoeken op internet" aan (`internet_aan()`), dan zoekt Lara gewone vragen meteen zelf op en vat ze het antwoord **lokaal op de telefoon** samen (in plaats van eerst te vragen of ze Barbara mag vragen). Privéwoorden blijven lokaal geweigerd door `zoek_antwoord()`.
- **Waarom**: Privégegevens verlaten het toestel of eigen netwerk niet, en Lara hoeft niet onnodig door te verwijzen naar Barbara voor opzoekwerk.

## D4. Alleen privé-adressen & whitelisted app-opdrachten
- **Keuze**: `Adres.isEigen()` + server `host_klopt()`, `HttpOnly; SameSite=Lax` cookie, `application/json` CSRF-check, vaste lijst `Opdracht.KAN`, bellen altijd via `ACTION_DIAL`.
- **Waarom**: Veilig gebruik over lokaal HTTP / Tailscale zonder verplichte HTTPS-setup.

## D5. Gesigneerde OTA-updates met automatische rollback
- **Keuze**: `starter.py` + `Bijwerker.java` gebruiken HTTPS, sha256 + RSA-SHA256 handtekeningcontrole, atomaire `os.replace` en `sqlite3.backup()` rollback.
- **Waarom**: De telefoon draait autonoom zonder handmatig ingrijpen in Termux.

## D6. Doelhardware & enkel Ollama-model tegelijk in RAM
- **Keuze**: De server blijft voorlopig op de **OnePlus 10 Pro (12 GB RAM)** draaien. Er staat nooit meer dan één Ollama-model tegelijk in het werkgeheugen (`geef_model_vrij(MODEL)`), en `herstel_na_uitval()` valt na een crash terug op het kleinste `MODEL` (`gemma4:e2b`).
- **Gevolg voor Gemma 4 upgrade**: Op 12 GB totaal toestelgeheugen (gedeeld met Android, Termux, SQLite, WebView en spraak) is `gemma4:e4b` (~6,6 GB in `BEKENDE_MODELLEN`) waarschijnlijk de bovengrens voor stabiel lokaal draaien; `gemma4:12b` vereist vooraf een echte RAM-/latentietest of een aparte server. `num_ctx: 6144` staat nog verspreid hardcoded en moet bij de upgrade centraal worden bekeken.

## D7. Tweetrapstrigger & echo-bescherming
- **Keuze**: Vosk-triggerwoord lokaal + `Trigger.echtGezegd()` controleert "stop"/"nee" tegen de woorden van het eigen antwoord.
- **Waarom**: Voorkomt dat de assistent haar eigen stem uit de luidspreker als onderbreking ziet.

## D8. Backwards-compatibiliteit via capability-flags
- **Keuze**: App stuurt `kan=...` mee (`/api/bericht`, `/api/app-werk`).
- **Waarom**: App en server worden onafhankelijk bijgewerkt.

## D9. Budget-module voorlopig stabiel / bevroren
- **Keuze**: De huidige budget-module (privé/zaak/btw/potjes/vaste lasten, `budget_*` tabellen) geldt als af en wordt niet ongevraagd aangepast.
- **Waarom**: Focus ligt eerst op betrouwbaarheid en de model-upgrade; eventuele uitbreidingen volgen later expliciet.

## D10. Geïsoleerde AI Studio preview & PR-workflow
- **Keuze**: Feature-branches + Pull Requests naar `main` (uitgaves apart op `uitgave`). AI Studio preview-bestanden staan geïsoleerd in `preview/` + minimale root `package.json` (0 npm-dependencies, leest alleen repo-metadata/docs).
- **Waarom**: De echte Android/Python-code blijft onaangetast en de samenwerkingsdocumentatie blijft overzichtelijk voor beide AI's.

## D11. Handmatige GitHub Actions release-workflow (`.github/workflows/uitgave.yml`)
- **Keuze**: Releases naar branch `uitgave` verlopen optioneel via `workflow_dispatch` (`server`, `app` of `beide`) met sleutels in GitHub Repository Secrets (`UPDATE_SLEUTEL_PEM`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_WACHTWOORD`).
- **Waarom**: Beide AI's (Gemini/AI Studio en Claude) kunnen dezelfde veilige release-pipeline gebruiken zonder ooit private sleutels te zien, en gewone commits op `main` triggeren nooit per ongeluk een update op de telefoon. Bestaande ongewijzigde artefacten op branch `uitgave` blijven bewaard.

## D12. Documenten op aparte toestellen & volledig sequentieel lezen
- **Keuze**: Het dagelijkse toestel kiest mappen via `ACTION_OPEN_DOCUMENT_TREE` (geen brede opslagrechten) en stuurt alleen een lichte catalogus naar de server; pas bij een leesvraag wordt het bestand gestreamd naar `/api/documenten-upload`. De Termux-server parseert Office/tekst in pure Python stdlib (`.pdf` via `pdftotext`/`poppler`), bewaart een blijvend leesbaar `.txt`-geheugen in `~/assistent/documenten/` (zodat het weken later offline raadpleegbaar blijft), en leest het hele document stuk-voor-stuk met overlap binnen `num_ctx: 6144`. Documenttermen staan in `EIGEN_WOORDEN` (altijd lokaal).
- **Waarom**: Werkt met twee aparte toestellen, blijft binnen de 12 GB RAM-limiet van de OnePlus 10 Pro zonder delen over te slaan, en vraagt geen nieuwe pip- of Android-dependencies.

