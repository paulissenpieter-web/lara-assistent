#!/usr/bin/env bash
# Installeert stable-diffusion.cpp (sd-cli) + een compact lokaal beeldmodel in Termux (ARM64, OnePlus 10 Pro / 12 GB RAM).
# Gebruik:
#   bash gereedschap/haal_beeldmodel.sh            # standaard: sd15 (compact ~1.1 GB, stabiel op 12 GB RAM)
#   bash gereedschap/haal_beeldmodel.sh turbo      # SDXL-Turbo Q4_0 (~2.1 GB, snel in 4 stappen)
#   bash gereedschap/haal_beeldmodel.sh sd15 /pad/naar/beeldmap
set -euo pipefail

SOORT="${1:-sd15}"
DOELMAP="${2:-$HOME/assistent/beeld}"
mkdir -p "$DOELMAP"

echo "=== Lara lokale foto-generator installatie ==="
echo "Doelmap : $DOELMAP"
echo "Model   : $SOORT"
echo ""

if command -v termux-wake-lock >/dev/null 2>&1; then
  termux-wake-lock || true
fi

echo "Stap 1/3: Benodigde bouwtools controleren (cmake, clang, make, git, curl)..."
if command -v pkg >/dev/null 2>&1; then
  pkg install -y -o Dpkg::Options::=--force-confold cmake clang make git curl
else
  for tool in cmake git curl; do
    command -v "$tool" >/dev/null 2>&1 || { echo "Ontbrekend programma: $tool"; exit 1; }
  done
fi

BINAIR="$DOELMAP/sd-cli"
if [ ! -x "$BINAIR" ]; then
  echo ""
  echo "Stap 2/3: stable-diffusion.cpp ophalen en compileren (5 tot 15 minuten)..."
  BRON="$DOELMAP/src-sd-cpp"
  if [ ! -f "$BRON/CMakeLists.txt" ] || [ ! -f "$BRON/ggml/CMakeLists.txt" ]; then
    rm -rf "$BRON"
    git clone --depth 1 --recursive https://github.com/leejet/stable-diffusion.cpp.git "$BRON"
  fi
  rm -rf "$BRON/build"
  # In Termux faalt de meegeleverde libwebp op ontbrekende Android NDK cpufeatures; we bewaren toch alleen PNG.
  cmake -S "$BRON" -B "$BRON/build" \
    -DCMAKE_BUILD_TYPE=Release \
    -DBUILD_SHARED_LIBS=OFF \
    -DSD_BUILD_EXAMPLES=ON \
    -DSD_WEBP=OFF \
    -DSD_WEBM=OFF \
    -DSD_OPUS=OFF \
    -DSD_OPENSSL=OFF
  cmake --build "$BRON/build" --config Release --target sd-cli -j 4
  if [ -x "$BRON/build/bin/sd-cli" ]; then
    cp "$BRON/build/bin/sd-cli" "$BINAIR"
  elif [ -x "$BRON/build/bin/sd" ]; then
    cp "$BRON/build/bin/sd" "$BINAIR"
  else
    echo "Fout: kon gecompileerde sd-cli/sd binary niet vinden in $BRON/build/bin/"
    exit 1
  fi
  chmod +x "$BINAIR"
  rm -rf "$BRON"
else
  echo "Stap 2/3: $BINAIR staat al klaar."
fi

echo ""
echo "Stap 3/3: Gekwantiseerd beeldmodel ophalen..."
if [ "$SOORT" = "turbo" ]; then
  BESTAND="$DOELMAP/sdxl-turbo-q4_0.gguf"
  URL="https://huggingface.co/FraserB-dev/sdxl-turbo-gguf/resolve/main/sdxl_turbo-q4_0.gguf"
else
  BESTAND="$DOELMAP/sd-v1-5-q4_0.gguf"
  URL="https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF/resolve/main/stable-diffusion-v1-5-pruned-emaonly-Q4_0.gguf"
fi

if [ ! -f "$BESTAND" ]; then
  TMP="$BESTAND.deel"
  rm -f "$TMP"
  curl -fL --retry 3 -C - -o "$TMP" "$URL"
  mv "$TMP" "$BESTAND"
else
  echo "Model bestaat al: $BESTAND"
fi

echo ""
echo "Klaar! Lara herkent de lokale foto-generator nu automatisch bij Instellingen -> Foto-generator."
echo "Binair : $BINAIR"
echo "Model  : $BESTAND"
