import fs from 'node:fs';
import path from 'node:path';
import {build} from 'esbuild';
const generated='../app/src/main/assets/generated/';
const out='../app/src/main/assets/precision/';
fs.mkdirSync(out,{recursive:true});
const rows=n=>fs.readFileSync(generated+n,'utf8').trim().split('\n').map(l=>l.split('\t'));
const champion=new Set(rows('champions_moves.tsv').map(x=>x[0]));
const catalog={moves:rows('moves.tsv').filter(m=>champion.has(m[0])).map(m=>({id:m[0],ko:m[1],type:m[2],power:+m[4],accuracy:+m[5]})),species:rows('catalog.tsv').filter(s=>s[11]==='champions-m-d-candidate').map(s=>({id:s[0],ko:s[2],en:s[5]})),learnsets:Object.fromEntries(rows('learnsets.tsv').map(r=>[r[0],r[1].split(',')])),abilities:rows('abilities.tsv').map(a=>({id:a[1],ko:a[2]})),items:rows('items.tsv').map(a=>({id:a[1],ko:a[2]}))};
fs.writeFileSync(out+'catalog.bundle.js','globalThis.RankOneCatalog='+JSON.stringify(catalog)+';\n');
await build({entryPoints:['browser.mjs'],bundle:true,platform:'browser',format:'iife',target:'chrome100',minify:true,legalComments:'eof',outfile:out+'engine.bundle.js'});
for(const name of ['sim','mods','streams','sets']){const p='node_modules/@pkmn/'+name+'/LICENSE';if(fs.existsSync(p))fs.copyFileSync(p,out+'LICENSE-pkmn-'+name+'.txt');}
for(const name of ['ts-chacha20']){const dir='node_modules/'+name;const p=fs.readdirSync(dir).find(x=>x.toLowerCase().startsWith('license'));if(p)fs.copyFileSync(dir+'/'+p,out+'LICENSE-'+name+'.txt');}
fs.copyFileSync('coverage.json',out+'coverage.json');
console.log('Offline engine bundle bytes',fs.statSync(out+'engine.bundle.js').size);
