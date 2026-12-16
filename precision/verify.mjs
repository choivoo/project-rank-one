import fs from 'node:fs';
import assert from 'node:assert/strict';
import {dex,resolveMove,coverage,createBattle,legal,step,rank,view,VERSION,validate,selectRoster} from './engine.mjs';
const ids=fs.readFileSync('../app/src/main/assets/generated/champions_moves.tsv','utf8').trim().split(/\s+/);
assert.equal(ids.length,520);
const c=coverage(ids),missing=c.filter(m=>!m.exists),past=c.filter(m=>m.nonstandard==='Past');
console.log(VERSION, 'mapped', c.length-missing.length,'/',c.length,'past status',past.length,'missing',missing.map(x=>x.id));
const source=(species,moves,ability)=>({species,moves,ability,nature:'Serious'});
const failures=[],conditional=[];
for(const raw of ids){
 try{
  if(!resolveMove(raw).exists)throw Error('missing move');
  const b=createBattle([source('Garchomp',[raw],'Sand Veil'),source('Gengar',['shadow-ball'],'Cursed Body')],[source('Primarina',['surf'],'Torrent'),source('Dragonite',['dragon-claw'],'Inner Focus')],{seed:[1,2,3,4]});
  assert(legal(b,0).includes('move 1'),'move not offered');
  step(b,'move 1','move 1');assert(b.turn>=1);for(const side of b.sides)for(const p of side.pokemon)assert(p.hp>=0&&p.hp<=p.maxhp);
  const line=b.log.some(l=>l.includes('|move|')&&l.includes(resolveMove(raw).name));if(!line)conditional.push(raw);
  b.destroy?.();
 }catch(e){failures.push({move:raw,error:e.message});}
}
const b=createBattle([source('Garchomp',['earthquake','swords-dance'],'Sand Veil')],[source('Primarina',['moonblast','protect'],'Torrent')]);
const choices=rank(b,0,100);assert(choices.length>=2);assert(choices.some(c=>c.count>0));console.log('rank',choices.map(c=>[c.action,c.score]));console.log('snapshot',view(b).turn);
const six=[source('Garchomp',['earthquake','dragon-claw'],'Rough Skin'),source('Primarina',['moonblast','surf'],'Torrent'),source('Kingambit',['kowtow-cleave','sucker-punch'],'Supreme Overlord'),source('Gengar',['shadow-ball','sludge-bomb'],'Cursed Body'),source('Dragonite',['extreme-speed','dragon-dance'],'Multiscale'),source('Azumarill',['play-rough','aqua-jet'],'Huge Power')].map(x=>({...x,evs:{hp:2,atk:32,spe:32}}));
assert.deepEqual(validate(six),[]);
const roster=selectRoster(six,six);assert.equal(roster.length,3);assert.equal(new Set(roster).size,3);
const strict=createBattle(six,six.slice().reverse(),{strict:true});assert.deepEqual(strict.sides.map(x=>x.pokemon.length),[3,3]);step(strict,legal(strict,0)[0],legal(strict,1)[0]);assert.equal(strict.turn,2);strict.destroy?.();
console.log('PASS strict M-D fixture, 6→3 selection, one turn');
const selfplay=[];
for(let n=1;n<=3;n++){
 const game=createBattle(six,six.slice().reverse(),{strict:true,seed:[n,2,3,4]});let steps=0;
 while(!game.ended&&steps<30){
  const before=JSON.stringify(game.toJSON());
  const a=rank(game,0,130)[0]?.action??legal(game,0)[0],b=rank(game,1,130)[0]?.action??legal(game,1)[0];
  assert.equal(JSON.stringify(game.toJSON()),before,'branch must not mutate live state');
  step(game,a,b);steps++;
  for(const side of game.sides)for(const p of side.pokemon)assert(p.hp>=0&&p.hp<=p.maxhp);
 }
 assert(steps>=1);selfplay.push({steps,turn:game.turn,ended:game.ended});game.destroy?.();
}
console.log('PASS multi-turn selfplay and live-state isolation',selfplay);
let result={engine:VERSION,total:ids.length,mapped:c.length-missing.length,past:past.map(x=>x.id),executedWithoutException:ids.length-failures.length,strictSixToThreeFixturePassed:true,selfplay,conditionalNoMoveLog:conditional,failures,notes:'Technical fixture runs in custom singles; natural condition failures are not mechanics accuracy certification.'};
fs.writeFileSync('coverage.json',JSON.stringify(result,null,2));console.log(JSON.stringify(result,null,2));
assert.equal(missing.length,0,'all candidate identifiers must map');assert.equal(failures.length,0,'all candidate actions must be callable in the fixture');
