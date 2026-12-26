# CLAUDE.md

Lees bij start eerst `HANDOFF.md` (de TL;DR bovenaan geeft direct context met minimaal tokenverbruik) en volg de projectregels en codeerstijl in `AGENTS.md`.

- Architectuurkeuzes: `DECISIONS.md`.
- Lees `server/assistent.py` (21k+ regels) nooit integraal; gebruik `grep -n` en lees gericht.
- De budget-module is voorlopig af; niet ongevraagd refactoren.
- Bestanden in `preview/` (en root `package.json`) zijn uitsluitend voor de AI Studio web-preview — negeer ze voor Android/Termux-werk en pas ze alleen aan als daarom wordt gevraagd.
- Werk `HANDOFF.md` bij vóór je de sessie afsluit.
