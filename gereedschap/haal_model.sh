#!/bin/sh
# Haalt het Nederlandse luistermodel op (Vosk small-nl 0.22, Apache 2.0) en controleert het.
set -e
cd "$(dirname "$0")/.."; doel=app/src/main/assets/model
[ -f "$doel/am/final.mdl" ] && exit 0
t=$(mktemp -d)
curl -fsSL -o "$t/m.zip" https://huggingface.co/rhasspy/vosk-models/resolve/main/nl/vosk-model-small-nl-0.22.zip
echo "039811c3b829de64e4f123a9f684a53784005b212a346ac0b899dc7efce2ed0a  $t/m.zip" | sha256sum -c -
unzip -q "$t/m.zip" -d "$t"; mkdir -p "$doel"; cp -r "$t"/vosk-model-small-nl-0.22/. "$doel"/; rm -r "$t"
