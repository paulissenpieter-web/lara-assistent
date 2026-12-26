# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.8` (code `19`), Server `UITGAVE = 61` (`server/assistent.py`, ~25.100 regels; bevat volledige Jarvis Fase 1 + Fase 2, klaar voor server-uitgave via `uitgave.yml`).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Wachten op seintje voor **Fase 3** (Android-app: "Delen naar Lara", meerdere mappen, automatische deadlines/taken uit documenten (#2), Syncthing/PC-sync en Bluetooth-auto-signaal) of eerst server-release `UITGAVE = 61` testen.
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-26 (AI Studio) — `UITGAVE` verhoogd naar `61` + volledige Jarvis **Fase 2** in `server/assistent.py`: situatie-bewuste modi (Auto/Werk/Thuis/Nacht + spraakwissel + locatie-ritme leren via `situatie_ritme`/`verblijven`), verenigde tijdlijn & avondafsluiting (*"Sluit mijn dag af"* + taken doorschuiven met undo), lokale Philips Hue LAN-koppeling (SSDP/LAN-only IPv4, geen cloud, kamers/dimmen/scènes/status), en twee nieuwe Instellingen-kaarten.
- **Echte app/server aangeraakt?**: Ja — `server/assistent.py` (`UITGAVE = 61`). `versie.properties` bewust ongewijzigd (`2.8` / `19`, 100% server-only).
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Korte noot toegevoegd onderaan over `UITGAVE = 54` (geen verzonnen changelog voor 44–54).
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java`. Tip Termux voor PDF: `pkg install poppler`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 61`, Fase 2) — Situatie-modi Auto/Werk/Thuis/Nacht (`huidige_situatie`, `situatie_ritme`-tabel, locatie-gebaseerd thuisritme zodat dag-modus blijft zolang je niet thuis bent, spraakcommando's *"situatie werk/thuis/auto/nacht/automatisch"*, `POST /api/situatie`, `stijl_prompt`-aanpassing, `app_kijkt` `auto`-signaal); verenigde avondafsluiting (`maak_dag_overzicht`, `maak_avondafsluiting`, *"Sluit mijn dag af"*, 1-staps doorschuiven naar morgen met `met_spoor` undo, `GET /api/dag-overzicht`, `POST /api/dag-afsluiten`); lokale Philips Hue LAN-koppeling (`_is_lan_ip`, SSDP-zoekfunctie, `GET /api/hue`, `POST /api/hue-instellen`/`-koppel`/`-actie`, spraak voor aan/uit/dimmen/scènes/status + avond-check); Instellingen-kaarten + zelfbewustzijn bijgewerkt.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (Fase 1, mee in `UITGAVE = 61`) — Klant-koppeling + `alleen_lezen` (auto op facturen/contracten, PRAGMA-migratie, `POST /api/documenten-klant`, spraakcommando's); klantdossier (`verzamel_klantdossier`/`maak_klantdossier`, #4); lokaal zoeken over alle onthouden documenten + 2 documenten vergelijken (`zoek_alle_documenten`/`vergelijk_documenten`, #3); afspraak-briefing op aanvraag (#1); "Waar was ik mee bezig?"-hervatting (#9); meervoudige opdrachten in één zin (`splits_meervoudig`/`voer_meervoudig_uit` met voornaamwoord-herkenning en behoud van interactieve vragen + undo, #5).
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 60`) — Reentrant `_AISlot` verhelpt deadlock bij `antwoord_zelf()` en geneste `beantwoord_document()`; `zelf_past()` aangescherpt (o.a. *"Heb jij zelf geen suggesties?"* niet meer fout onderschept); Aurora houdt gewone gesprekken/suggesties/advies lokaal in eigen persoonlijkheid i.p.v. blind via DuckDuckGo; `SYSTEEM_WEBANTWOORD` + `is_mening_of_advies()` verwerken opzoekwerk bij advies tot een eigen antwoord zonder ruwe bronlinks.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 59`) — Live zelfbewustzijn (`mogelijkheden_nu()`, `zelf_past()`, `antwoord_zelf()`) beantwoordt "wat kun je (niet)?"-vragen eerlijk en lokaal zonder webzoeken; 16 persoonlijkheden (incl. Jarvis, TARS, Strenge planner, Flirterig) instelbaar per 4 situaties (Babbelen, Taken/uitstel met 0-ms reacties, Opzoekwerk, Documenten) + kort eigen stijlveld via Instellingen → Persoonlijkheid (`POST /api/persoonlijkheid`); Barbara blijft altijd kort en zakelijk.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 58`) + `Documenten.java` — Actief document/foto per gesprek (`DOC_ACTIEF`, 30 min TTL): duidelijke bijvragen gaan direct lokaal naar `beantwoord_document()`, twijfelgevallen vóór webzoeken vragen eerst (*document of internet?*, `DOC_KIES_BRON`, 5 min TTL); `document` toegevoegd aan `publieke_vragen`/`maak_geschiedenis`; `IOException` afgevangen bij `DocumentsContract.deleteDocument`.

## Relevante locaties voor de volgende taak (Gemma 4 upgrade)
- `server/assistent.py`:
  - regels 81–95: `OLLAMA_URL`, `MODEL`, `BEKENDE_MODELLEN`, `DENKMODELLEN`, wachttijden (`NA_STOP_WACHTTIJD`, `AI_WACHTTIJD`)
  - regels 2414–2452: `gekozen_model`, `opdracht_model`, `geef_model_vrij`, `kies_model`, `herstel_na_uitval`
  - regels 2486, 2488, 2594, 4091, 4205, 10189, 12968: hardcoded `num_ctx: 6144`
  - regel 16410: `ophalen`-lijst uit `BEKENDE_MODELLEN` voor de web-UI
- Controleer op de OnePlus 10 Pro (12 GB RAM) vrij RAM tijdens laden + responstijd + eventueel of `gemma4:e4b` stabiel blijft naast Android/Termux/spraak. Overweeg `num_ctx` pas te centraliseren in één constante als onderdeel van de upgrade.

## Open punten
- `LEESMIJ.md`: server-versies 44–54 ontbreken nog in de geschiedenis (vul eventueel aan vanuit `git log`).
- Overwegen (laag risico): simpele Python stdlib unittests voor kernlogica in `server/assistent.py` (zonder extra dependencies).
- Branch `collab/ai-setup`: beslis of `preview/` + root `package.json` alleen op `collab/ai-setup` blijven of mee naar `main` mogen (ze raken `app/`/`server/` niet).

## Checklist vóór release
- Verhoog `UITGAVE` in `server/assistent.py` en/of `code`/`naam` in `versie.properties`.
- Draai `python3 -m py_compile server/assistent.py server/starter.py` en relevante tests (`KernTest.java`, evt. `test_starter.py`).
- Bouw/onderteken buiten GitHub met `gereedschap/maak_uitgave.py` en push naar branch `uitgave`.
