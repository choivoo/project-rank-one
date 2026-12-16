#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
git clone --depth 1 --filter=blob:none --no-checkout https://github.com/PokeAPI/sprites.git "$tmp/sprites"
git -C "$tmp/sprites" sparse-checkout init --no-cone
printf '%s\n' '/LICENCE.txt' '/sprites/pokemon/*.png' '/sprites/pokemon/shiny/*.png' '/sprites/pokemon/back/*.png' '/sprites/pokemon/back/shiny/*.png' '/sprites/pokemon/other/official-artwork/*.png' '/sprites/pokemon/other/official-artwork/shiny/*.png' '/sprites/pokemon/female/*.png' '/sprites/pokemon/shiny/female/*.png' '/sprites/pokemon/back/female/*.png' '/sprites/pokemon/back/shiny/female/*.png' '/sprites/pokemon/other/home/*.png' '/sprites/pokemon/other/home/shiny/*.png' '/sprites/pokemon/other/home/female/*.png' '/sprites/pokemon/other/home/shiny/female/*.png' > "$tmp/sprites/.git/info/sparse-checkout"
git -C "$tmp/sprites" checkout
cp "$tmp/sprites/LICENCE.txt" "$tmp/sprite-license.txt" 2>/dev/null || true
sh build_core.sh
java -Xmx1800m -cp build/core tools/BuildVisionIndex.java "$tmp/sprites/sprites/pokemon" app/src/main/assets/generated
git -C "$tmp/sprites" rev-parse HEAD > app/src/main/assets/generated/vision/source-commit.txt

if [ -f "$tmp/sprite-license.txt" ]; then cp "$tmp/sprite-license.txt" app/src/main/assets/generated/vision/SOURCE_LICENSE.txt; fi
