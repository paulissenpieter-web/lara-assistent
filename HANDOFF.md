# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.9` (code `20`), Server `UITGAVE = 62` (`server/assistent.py` ~26.500 regels; bevat volledige Jarvis Fase 1 + Fase 2 + Fase 3 incl. ingebouwde handleiding, scherpere assistent-analyse & Aurora→Lara). Klaar om te pushen en uit te geven via `.github/workflows/uitgave.yml` (`doel: beide`).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Push naar GitHub en draai `uitgave.yml` met `doel: beide` (server `62` + app `2.9` / `code 20`). Fase 4 (lokale foto-generator) staat geparkeerd tot nader seintje.
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-27 (AI Studio) — Uitgave Fase 3 klaargezet: `UITGAVE = 62` (`server/assistent.py`), app `2.9` / `code = 20` (`versie.properties`) en `LEESMIJ.md` bijgewerkt. Bevat deadlines #2, Syncthing sync-mappen, Android *"Delen naar Lara"*, losse map verwijderen, Bluetooth Situatie Auto, ingebouwde handleiding (21 hoofdstukken), scherpere assistent-analyse en Aurora→Lara overal (met eenmalige migratie & behoud van interne sleutel `"aurora"`).
- **Echte app/server aangeraakt?**: Ja — `server/assistent.py` (`UITGAVE = 62`), `app/` (`versie.properties` `2.9` / `20`), `LEESMIJ.md`, `DECISIONS.md`.
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Korte noot toegevoegd onderaan over `2.9` / `UITGAVE = 62` (geen verzonnen changelog voor 44–54).
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java` (draai `./gradlew testDebugUnitTest` in CI/lokaal met Android SDK). Tip Termux voor PDF: `pkg install poppler`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-27 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 62`) + `app/` (`2.9` / `code 20`, Fase 3 release) — Versies opgehoogd en `LEESMIJ.md` bijgewerkt; Aurora overal hernoemd naar Lara (`MODUSSEN["aurora"]="Lara"`, standaardtrigger `"hallo lara"`, eenmalige migratie in `maak_databank` en `Keuzes.java`, web-UI `<span class="na">Lara</span>`, handleiding, app-instellingen, `STOP_ZIN`/`Tekst.isStop`, `Tekst.tochPrive`, met behoud van interne sleutel `"aurora"` voor compatibiliteit); ingebouwde doorzoekbare handleiding (21 hoofdstukken, `GET /api/handleiding` + Instellingen-zoekkaart); agenda/taken-tunnelvisie opgelost (`SYSTEEM*`, `_context_lijst_en_taken`, `_is_onterecht_agenda_of_taak`); #2 deadlines/actiepunten, PC/Syncthing sync-mappen (`alleen_lezen`), Android *"Delen naar Lara"*, losse map verwijderen, Bluetooth Situatie Auto en tests in `KernTest.java`.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 61`, Fase 2) — Situatie-modi Auto/Werk/Thuis/Nacht (`huidige_situatie`, `situatie_ritme`-tabel, locatie-gebaseerd thuisritme zodat dag-modus blijft zolang je niet thuis bent, spraakcommando's *"situatie werk/thuis/auto/nacht/automatisch"*, `POST /api/situatie`, `stijl_prompt`-aanpassing, `app_kijkt` `auto`-signaal); verenigde avondafsluiting (`maak_dag_overzicht`, `maak_avondafsluiting`, *"Sluit mijn dag af"*, 1-staps doorschuiven naar morgen met `met_spoor` undo, `GET /api/dag-overzicht`, `POST /api/dag-afsluiten`); lokale Philips Hue LAN-koppeling (`_is_lan_ip`, SSDP-zoekfunctie, `GET /api/hue`, `POST /api/hue-instellen`/`-koppel`/`-actie`, spraak voor aan/uit/dimmen/scènes/status + avond-check); Instellingen-kaarten + zelfbewustzijn bijgewerkt.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (Fase 1, mee in `UITGAVE = 61`) — Klant-koppeling + `alleen_lezen` (auto op facturen/contracten, PRAGMA-migratie, `POST /api/documenten-klant`, spraakcommando's); klantdossier (`verzamel_klantdossier`/`maak_klantdossier`, #4); lokaal zoeken over alle onthouden documenten + 2 documenten vergelijken (`zoek_alle_documenten`/`vergelijk_documenten`, #3); afspraak-briefing op aanvraag (#1); "Waar was ik mee bezig?"-hervatting (#9); meervoudige opdrachten in één zin (`splits_meervoudig`/`voer_meervoudig_uit` met voornaamwoord-herkenning en behoud van interactieve vragen + undo, #5).
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 60`) — Reentrant `_AISlot` verhelpt deadlock bij `antwoord_zelf()` en geneste `beantwoord_document()`; `zelf_past()` aangescherpt (o.a. *"Heb jij zelf geen suggesties?"* niet meer fout onderschept); Aurora houdt gewone gesprekken/suggesties/advies lokaal in eigen persoonlijkheid i.p.v. blind via DuckDuckGo; `SYSTEEM_WEBANTWOORD` + `is_mening_of_advies()` verwerken opzoekwerk bij advies tot een eigen antwoord zonder ruwe bronlinks.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 59`) — Live zelfbewustzijn (`mogelijkheden_nu()`, `zelf_past()`, `antwoord_zelf()`) beantwoordt "wat kun je (niet)?"-vragen eerlijk en lokaal zonder webzoeken; 16 persoonlijkheden (incl. Jarvis, TARS, Strenge planner, Flirterig) instelbaar per 4 situaties (Babbelen, Taken/uitstel met 0-ms reacties, Opzoekwerk, Documenten) + kort eigen stijlveld via Instellingen → Persoonlijkheid (`POST /api/persoonlijkheid`); Barbara blijft altijd kort en zakelijk.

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
