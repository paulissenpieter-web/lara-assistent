# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.6` (code `17`), Server `UITGAVE = 54` (`server/assistent.py`, 21.085 regels).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Lokaal model upgraden/testen: eerst `gemma4:e4b` (staat al in `BEKENDE_MODELLEN`, ~6,6 GB); check haalbaarheid `gemma4:12b` i.v.m. 12 GB totaal RAM.
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-25 (AI Studio) — samenwerkingsstructuur + `.github/workflows/uitgave.yml` (veilige release via GitHub Secrets naar branch `uitgave`) + geïsoleerde `preview/` + korte noot in `LEESMIJ.md`.
- **Echte app/server aangeraakt?**: Nee (`app/`, `server/`, `gereedschap/maak_uitgave.py`, `versie.properties` ongewijzigd).
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Korte noot toegevoegd onderaan over `UITGAVE = 54` (geen verzonnen changelog voor 44–54).
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-25 — Gemini (AI Studio) — `collab/ai-setup` — Handmatige release-workflow `.github/workflows/uitgave.yml` toegevoegd (`workflow_dispatch`, bewaart ongewijzigde artefacten op `uitgave`, controleert dat `UITGAVE`/`code` hoger is).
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
