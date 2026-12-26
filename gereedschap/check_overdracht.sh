#!/bin/sh
# Compacte stand van zaken voor een AI-overdracht (laag tokenverbruik).
set -eu

cd "$(dirname "$0")/.."

echo "=== VERSIES ==="
grep -E '^(UITGAVE|MODEL)\s*=' server/assistent.py | head -n 2 || true
grep -E '^(code|naam)=' versie.properties || true

echo ""
echo "=== DOCS ==="
for f in HANDOFF.md AGENTS.md CLAUDE.md DECISIONS.md; do
    [ -f "$f" ] && echo "ok: $f" || echo "ONTBREEKT: $f"
done

if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    echo ""
    echo "=== GIT ==="
    echo "branch: $(git branch --show-current)"
    git log -n 5 --oneline
    echo "--- gewijzigde bestanden ---"
    git status --short
else
    echo ""
    echo "=== GIT ==="
    echo "geen lokale git-map aanwezig"
fi
