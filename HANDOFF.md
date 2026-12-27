# HANDOFF.md

## TL;DR (max ~15 regels — lees dit eerst)
- **Stand**: App `2.9` (code `20`), Server `UITGAVE = 64` (`server/assistent.py` ~27.600 regels + `gereedschap/haal_beeldmodel.sh`; bevat Fase 1–4 + Termux-fix voor `assistent beeld`). Klaar om te pushen en via `uitgave.yml` uit te geven (`doel: server`).
- **Hardware**: OnePlus 10 Pro (**12 GB RAM**, Termux) — blijft voorlopig de server.
- **Actief model**: `gemma4:e2b` (`OLLAMA_URL` default `127.0.0.1:11434`, `num_ctx=6144`).
- **Volgende taak**: Push naar GitHub (`UITGAVE = 64`), update server via **Instellingen → Versie en bijwerken → Nu bijwerken**, en draai opnieuw `assistent beeld` in Termux.
- **Bevroren**: Budget-module (`budget_*`) is af — niet ongevraagd aanpassen.
- **Laatste wijziging**: 2026-12-27 (AI Studio) — Server `64`: Termux CMake-buildfout in `assistent beeld` / `gereedschap/haal_beeldmodel.sh` gefixt (`-DSD_WEBP=OFF -DSD_WEBM=OFF -DSD_OPUS=OFF -DSD_OPENSSL=OFF --target sd-cli`, zodat `thirdparty/libwebp` niet meer crasht op ontbrekende NDK `cpufeatures`), bestaande `src-sd-cpp`-clone hergebruikt, én de HuggingFace GGUF-downloadlinks gecorrigeerd naar geverifieerde publieke HTTP-200 bestanden (`sd-v1-5-q4_0.gguf` en `sdxl-turbo-q4_0.gguf`).
- **Echte app/server aangeraakt?**: Ja — `server/assistent.py` (`UITGAVE = 64`), `gereedschap/haal_beeldmodel.sh`, `LEESMIJ.md`.
- **Branch-afspraak**: Werk op feature-branch → PR naar `main`; AI Studio preview op `collab/ai-setup`; releases via `uitgave.yml` → branch `uitgave`.
- **Let op `LEESMIJ.md`**: Bijgewerkt t/m `UITGAVE = 64` / app `2.9`.
- **Niet aanraken zonder overleg**: `starter.py` handtekeninglogica, `Adres.isEigen()`, `UITGAVE`/`versie.properties` buiten releases.
- **Checks**: `python3 -m py_compile server/assistent.py server/starter.py` (**Python 3.12+**); Android tests in `KernTest.java`; `bash -n gereedschap/haal_beeldmodel.sh`. Tip Termux voor PDF: `pkg install poppler`; voor beeldmodel: `assistent beeld`.

---

## Recente wijzigingen (max 5 bullets, oudste eruit)
- 2026-12-27 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 64`) + `gereedschap/haal_beeldmodel.sh` + `LEESMIJ.md` — Termux-buildfout in `installeer_beeld()` en `haal_beeldmodel.sh` opgelost (`-DSD_WEBP=OFF -DSD_WEBM=OFF -DSD_OPUS=OFF -DSD_OPENSSL=OFF --target sd-cli` tegen `thirdparty/libwebp` `cpufeatures-webp` NDK-fout; hergebruikt bestaande `src-sd-cpp`-clone), én beide HuggingFace GGUF-URLs vervangen door geverifieerde HTTP-200 links (`second-state/stable-diffusion-v1-5-GGUF` `Q4_0` en `FraserB-dev/sdxl-turbo-gguf` `q4_0`).
- 2026-12-27 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 63`, Fase 4 release) + `gereedschap/haal_beeldmodel.sh` + `LEESMIJ.md` — Versie opgehoogd naar `63` (geen Android-app wijziging nodig); lokale foto-generator (#11, nul cloud): `gegenereerde_fotos`-tabel, automatische RAM-wissel (`_ontlaad_ollama_voor_beeld` → `_run_sd_cli` of `_run_foto_worker` op localhost/LAN zonder redirects → `_warm_na_beeld`), crash-herstel (`foto_bezig_crash`), strikte binaire allowlist & pad-opsluiting (`_veilig_beeld_pad`, `vind_gegenereerde_foto`), `GET /api/fotos` & `/api/foto-bestand`, `POST /api/foto-instellen`/`-maak`/`-verwijder`, spraak/chat (`foto_gen_past`/`doe_foto_gen`), inline chat/home-weergave via `bronLinks()`, Instellingen-studio & galerij (`#foto-groep`), Termux-installer (`assistent beeld` / `gereedschap/haal_beeldmodel.sh`), zelfbewustzijn + 22e handleiding-hoofdstuk (`foto_generator`), plus `maak()`-fix in `laadHandleiding()`.
- 2026-12-27 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 62`) + `app/` (`2.9` / `code 20`, Fase 3 release) — Versies opgehoogd en `LEESMIJ.md` bijgewerkt; Aurora overal hernoemd naar Lara (`MODUSSEN["aurora"]="Lara"`, standaardtrigger `"hallo lara"`, eenmalige migratie in `maak_databank` en `Keuzes.java`, web-UI `<span class="na">Lara</span>`, handleiding, app-instellingen, `STOP_ZIN`/`Tekst.isStop`, `Tekst.tochPrive`, met behoud van interne sleutel `"aurora"` voor compatibiliteit); ingebouwde doorzoekbare handleiding (21 hoofdstukken, `GET /api/handleiding` + Instellingen-zoekkaart); agenda/taken-tunnelvisie opgelost (`SYSTEEM*`, `_context_lijst_en_taken`, `_is_onterecht_agenda_of_taak`); #2 deadlines/actiepunten, PC/Syncthing sync-mappen (`alleen_lezen`), Android *"Delen naar Lara"*, losse map verwijderen, Bluetooth Situatie Auto en tests in `KernTest.java`.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 61`, Fase 2) — Situatie-modi Auto/Werk/Thuis/Nacht (`huidige_situatie`, `situatie_ritme`-tabel, locatie-gebaseerd thuisritme zodat dag-modus blijft zolang je niet thuis bent, spraakcommando's *"situatie werk/thuis/auto/nacht/automatisch"*, `POST /api/situatie`, `stijl_prompt`-aanpassing, `app_kijkt` `auto`-signaal); verenigde avondafsluiting (`maak_dag_overzicht`, `maak_avondafsluiting`, *"Sluit mijn dag af"*, 1-staps doorschuiven naar morgen met `met_spoor` undo, `GET /api/dag-overzicht`, `POST /api/dag-afsluiten`); lokale Philips Hue LAN-koppeling (`_is_lan_ip`, SSDP-zoekfunctie, `GET /api/hue`, `POST /api/hue-instellen`/`-koppel`/`-actie`, spraak voor aan/uit/dimmen/scènes/status + avond-check); Instellingen-kaarten + zelfbewustzijn bijgewerkt.
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (Fase 1, mee in `UITGAVE = 61`) — Klant-koppeling + `alleen_lezen` (auto op facturen/contracten, PRAGMA-migratie, `POST /api/documenten-klant`, spraakcommando's); klantdossier (`verzamel_klantdossier`/`maak_klantdossier`, #4); lokaal zoeken over alle onthouden documenten + 2 documenten vergelijken (`zoek_alle_documenten`/`vergelijk_documenten`, #3); afspraak-briefing op aanvraag (#1); "Waar was ik mee bezig?"-hervatting (#9); meervoudige opdrachten in één zin (`splits_meervoudig`/`voer_meervoudig_uit` met voornaamwoord-herkenning en behoud van interactieve vragen + undo, #5).
- 2026-12-26 — Gemini (AI Studio) — `server/assistent.py` (`UITGAVE = 60`) — Reentrant `_AISlot` verhelpt deadlock bij `antwoord_zelf()` en geneste `beantwoord_document()`; `zelf_past()` aangescherpt (o.a. *"Heb jij zelf geen suggesties?"* niet meer fout onderschept); Aurora houdt gewone gesprekken/suggesties/advies lokaal in eigen persoonlijkheid i.p.v. blind via DuckDuckGo; `SYSTEEM_WEBANTWOORD` + `is_mening_of_advies()` verwerken opzoekwerk bij advies tot een eigen antwoord zonder ruwe bronlinks.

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
