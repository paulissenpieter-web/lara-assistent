# AI Studio preview (`preview/`)

Deze map + de minimale root `package.json` bestaan **uitsluitend** zodat de web-preview in AI Studio op poort 3000 start.

- Nul npm-dependencies (alleen Node.js 22 built-ins).
- Leest uitsluitend echte repo-metadata (`versie.properties`, kop van `server/assistent.py`) en de samenwerkingsdocumenten (`HANDOFF.md`, `AGENTS.md`, `DECISIONS.md`, `CLAUDE.md`, `LEESMIJ.md`).
- Raakt `app/`, `server/` en `gereedschap/maak_uitgave.py` niet aan.
- Houd deze map en `package.json` bij voorkeur op branch `collab/ai-setup`; Android/Termux-releases gebruiken ze niet.
