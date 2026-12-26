# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.8` (code `19`), Server `UITGAVE = 59` (`server/assistent.py`, ~23.100 regels).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Lokaal model upgraden/testen (`gemma4:e4b`, ~6,6 GB; check haalbaarheid `gemma4:12b`).
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-26 (AI Studio) — `UITGAVE = 59`: live zelfbewustzijn (`mogelijkheden_nu`, `zelf_past`, `antwoord_zelf` lokaal zonder webzoeken) + 16 persoonlijkheden per 4 situaties (`babbelen`, `taken`, `opzoeken`, `documenten`) + eigen stijlveld (`POST /api/persoonlijkheid`, Instellingen → Persoonlijkheid); Barbara blijft zakelijk/kort.
- **Echte app/server aangeraakt?**: Ja — `server/assistent.py` (`UITGAVE = 59`).
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Korte noot toegevoegd onderaan over `UITGAVE = 54` (geen verzonnen changelog voor 44–54).
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java`. Tip Termux voor PDF: `pkg install poppler`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 59`) — Live zelfbewustzijn (`mogelijkheden_nu()`, `zelf_past()`, `antwoord_zelf()`) beantwoordt "wat kun je (niet)?"-vragen eerlijk en lokaal zonder webzoeken; 16 persoonlijkheden (incl. Jarvis, TARS, Strenge planner, Flirterig) instelbaar per 4 situaties (Babbelen, Taken/uitstel met 0-ms reacties, Opzoekwerk, Documenten) + kort eigen stijlveld via Instellingen → Persoonlijkheid (`POST /api/persoonlijkheid`); Barbara blijft altijd kort en zakelijk.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 58`) + `Documenten.java` — Actief document/foto per gesprek (`DOC_ACTIEF`, 30 min TTL): duidelijke bijvragen gaan direct lokaal naar `beantwoord_document()`, twijfelgevallen vóór webzoeken vragen eerst (*document of internet?*, `DOC_KIES_BRON`, 5 min TTL); `document` toegevoegd aan `publieke_vragen`/`maak_geschiedenis`; `IOException` afgevangen bij `DocumentsContract.deleteDocument`.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 57`) + app `2.8 (code 19)` — `+`-knop in chat voor document/foto-upload (`POST /api/chat-upload`, `GET /api/documenten-bestand`, capability `document_bewaar`), limiet verhoogd naar 50 MB, foto's mee in map-scan (limiet 1000) en lokale Ollama-analyse, tijdelijk origineel wordt gewist na bewaren in telefoonmap (compact `.txt`-geheugen blijft op server), en live voortgangsbalk via `doc_status`.
- 2026-12-26 — Gemini (AI Studio) — `.github/workflows/uitgave.yml` — Automatische `push`-trigger op `main` toegevoegd (naast handmatige `workflow_dispatch`): publiceert alleen server en/of app als `UITGAVE` / `code` streng hoger is dan op branch `uitgave`, inclusief controle op verboden bestanden.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 56`) — `DOC_SAMENVATTEN` + `_splits_doc_samenvat()` toegevoegd zodat o.a. *"... samenvatten ..."*, *"samen in 5 punten"* en *"voor het vak mechanica"* betrouwbaar matchen; extra instructie gaat mee naar Ollama en overschrijft de algemene gecachete samenvatting niet.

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
