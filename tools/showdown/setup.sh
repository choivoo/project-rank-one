#!/usr/bin/env bash
# Reproducible Pokémon Showdown setup for the RankOne bot bridge.
# npm pokemon-showdown 0.11.11 predates the Champions Reg M-D format, so this script
# overlays the needed sources from the smogon/pokemon-showdown repository (raw.githubusercontent.com),
# transpiles them with esbuild and registers "[Gen 9 Champions] BSS Reg M-D".
# Usage: tools/showdown/setup.sh [git-ref]   (default: master)
set -euo pipefail
cd "$(dirname "$0")"
REF="${1:-master}"
RAW="https://raw.githubusercontent.com/smogon/pokemon-showdown/$REF"
npm install --no-audit --no-fund >/dev/null
DIST=node_modules/pokemon-showdown/dist
SRC=md-src
TS_FILES="
data/abilities.ts data/aliases.ts data/conditions.ts data/formats-data.ts data/items.ts data/learnsets.ts
data/moves.ts data/natures.ts data/pokedex.ts data/rulesets.ts data/scripts.ts data/tags.ts data/typechart.ts
data/mods/champions/abilities.ts data/mods/champions/conditions.ts data/mods/champions/formats-data.ts
data/mods/champions/items.ts data/mods/champions/learnsets.ts data/mods/champions/moves.ts
data/mods/champions/rulesets.ts data/mods/champions/scripts.ts
data/random-battles/champions/teams.ts data/random-battles/gen9/teams.ts
lib/crashlogger.ts lib/dashycode.ts lib/database.ts lib/fs.ts lib/index.ts lib/net.ts lib/process-manager.ts
lib/repl.ts lib/sql.ts lib/static-server.ts lib/streams.ts lib/utils.ts
sim/battle-actions.ts sim/battle-queue.ts sim/battle-stream.ts sim/battle.ts sim/dex-abilities.ts
sim/dex-conditions.ts sim/dex-data.ts sim/dex-formats.ts sim/dex-items.ts sim/dex-moves.ts sim/dex-species.ts
sim/dex-text.ts sim/dex.ts sim/field.ts sim/index.ts sim/pokemon.ts sim/prng.ts sim/side.ts sim/state.ts
sim/team-validator.ts sim/teams.ts sim/tools/exhaustive-runner.ts sim/tools/multi-random-runner.ts
sim/tools/random-player-ai.ts sim/tools/runner.ts"
JSON_FILES="
data/random-battles/champions/sets.json data/random-battles/champions/doubles-sets.json
data/random-battles/champions/rrr-sets.json data/random-battles/gen9/sets.json data/random-battles/gen9/doubles-sets.json"
fetch(){ mkdir -p "$(dirname "$2")"; curl -fsSL --retry 3 "$RAW/$1" -o "$2"; }
for f in $TS_FILES; do
  fetch "$f" "$SRC/$f"
  out="$DIST/${f%.ts}.js"; mkdir -p "$(dirname "$out")"
  npx esbuild "$SRC/$f" --format=cjs --platform=node --target=node18 --outfile="$out" --log-level=error
done
for f in $JSON_FILES; do fetch "$f" "$DIST/$f"; done
node - "$DIST/config/formats.js" <<'JS'
const fs=require('fs');const p=process.argv[2];let s=fs.readFileSync(p,'utf8');
if(!s.includes('BSS Reg M-D')){
  const anchor='name: "[Gen 9 Champions] BSS Reg M-B",';const i=s.indexOf(anchor);
  if(i<0)throw new Error('M-B anchor not found');
  const end=s.indexOf('},',i)+2;
  s=s.slice(0,end)+'\n  {\n    name: "[Gen 9 Champions] BSS Reg M-D",\n    mod: "champions",\n    bestOfDefault: true,\n    ruleset: ["Flat Rules", "VGC Timer"]\n  },'+s.slice(end);
  fs.writeFileSync(p,s);
}
JS
node -e "const {Dex}=require('./$DIST/sim');const f=Dex.formats.get('gen9championsbssregmd');if(!f.exists)throw new Error('M-D missing');console.log('ok:',f.name,'mod',f.mod)"
