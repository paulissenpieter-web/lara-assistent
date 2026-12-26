## Samenvatting
- 

## Type wijziging
- [ ] Functie (`feat`)
- [ ] Oplossing (`fix`)
- [ ] Documentatie / samenwerking (`docs` / `collab`)
- [ ] Refactor

## Controlelijst
- [ ] Codeerstijl uit `AGENTS.md` gevolgd (Nederlands, geen nieuwe dependencies, `db_slot` / `Adres.isEigen` / `Opdracht.KAN` intact).
- [ ] Budget-module niet ongevraagd gewijzigd.
- [ ] `HANDOFF.md` bijgewerkt (TL;DR ≤ 15 regels) voor de volgende AI.
- [ ] `DECISIONS.md` bijgewerkt indien een blijvende architectuurkeuze veranderde.
- [ ] Bij release: `UITGAVE` (`server/assistent.py`) en/of `versie.properties` opgehoogd.
- [ ] Geen sleutels (`*.pem`, `*.jks`, `*.p12`), `sleutels/` of Vosk-model meegecommit.
- [ ] Geen onbedoelde `preview/`-wijzigingen in een Android/Termux-release.

## Uitgevoerde checks
- `python3 -m py_compile server/assistent.py server/starter.py`: 
- Tests (`KernTest.java` / `test_starter.py`): 
