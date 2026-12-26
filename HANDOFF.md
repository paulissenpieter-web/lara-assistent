# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.7` (code `18`), Server `UITGAVE = 56` (`server/assistent.py`, ~21.800 regels).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Documenten-feature inpassen op GitHub + release; daarna lokaal model upgraden/testen (`gemma4:e4b`, ~6,6 GB; check haalbaarheid `gemma4:12b`).
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-26 (AI Studio) — Documentherkenning verbeterd in `server/assistent.py` (`UITGAVE = 56`): `... samenvatten ...`, `samen in 5 punten`, extra instructies (`vraag`) doorgeven aan Ollama zonder de algemene cache te overschrijven.
- **Echte app/server aangeraakt?**: Ja — `server/assistent.py` (`UITGAVE = 56`), `versie.properties` (`2.7` / `18`), `Documenten.java`, `Keuzes.java`, `Server.java`, `Opdracht.java`, `InstellingenActivity.java`, `HoofdActivity.java`.
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Korte noot toegevoegd onderaan over `UITGAVE = 54` (geen verzonnen changelog voor 44–54).
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java`. Tip Termux voor PDF: `pkg install poppler`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-26 — Gemini (AI Studio) — `.github/workflows/uitgave.yml` — Automatische `push`-trigger op `main` toegevoegd (naast handmatige `workflow_dispatch`): publiceert alleen server en/of app als `UITGAVE` / `code` streng hoger is dan op branch `uitgave`, inclusief controle op verboden bestanden.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 56`) — `DOC_SAMENVATTEN` + `_splits_doc_samenvat()` toegevoegd zodat o.a. *"... samenvatten ..."*, *"samen in 5 punten"* en *"voor het vak mechanica"* betrouwbaar matchen; extra instructie gaat mee naar Ollama en overschrijft de algemene gecachete samenvatting niet.
- 2026-12-25 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 56`) + app `2.7 (code 18)` — Documententoegang via Android mappenkiezer (`ACTION_OPEN_DOCUMENT_TREE`), lichte catalogus-sync, binaire stream-upload, pure-stdlib parsers (`.txt/.md/.csv/.docx/.xlsx/.pptx/.odt`) + `pdftotext` voor `.pdf`, volledig sequentieel lezen met overlap + exacte Excel-berekeningen, blijvend leesbaar `.txt`-geheugen op server, alles lokaal via `EIGEN_WOORDEN`.
- 2026-12-25 — Gemini (AI Studio) — `server/assistent.py` — Aurora zoekt bij `internet_aan()` direct zelf op (in `zoek_op`, `except NaarBarbara`, `lees_vervolg`) i.p.v. eerst naar Barbara te vragen; privéwoorden blijven geblokkeerd in `zoek_antwoord()` en samenvatting blijft lokaal via Ollama.
- 2026-12-25 — Gemini (AI Studio) — `collab/ai-setup` — Volledige samenwerkingsstructuur, PR-template, CI-check, overdracht-script en geïsoleerd preview-dashboard toegevoegd; verwijzing onderaan `LEESMIJ.md` geplaatst.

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
