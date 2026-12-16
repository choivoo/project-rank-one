// Independent tactical analysis using MIT-licensed @pkmn/sim and @pkmn/mods.
// Community simulator rules, not official Nintendo game implementation.
import { Dex, Battle, TeamValidator, PRNG } from '@pkmn/sim';
import * as champions from '@pkmn/mods/champions';
export const VERSION='@pkmn/sim 0.11.3 + @pkmn/mods/champions 0.11.3';
export const dex=Dex.mod('champions',champions);
Dex.formats.extend(champions.Formats);
export const id=x=>String(x??'').toLowerCase().replace(/[^a-z0-9]/g,'');
const aliases={vicegrip:'visegrip',visegrip:'vicegrip'};
export const resolveMove=raw=>{
 const key=id(raw);let m=dex.moves.get(key);
 if(!m.exists&&aliases[key])m=dex.moves.get(aliases[key]);
 return m;
};
export function coverage(ids){
 return ids.map(raw=>{const m=resolveMove(raw);return {id:raw,engineId:m.id,name:m.name,exists:!!m.exists,nonstandard:m.isNonstandard??null,category:m.category,type:m.type,power:m.basePower,accuracy:m.accuracy,priority:m.priority,pp:m.pp,target:m.target};});
}
const speciesAliases={taurospaldeacombatbreed:'taurospaldeacombat',taurospaldeablazebreed:'taurospaldeablaze',taurospaldeaaquabreed:'taurospaldeaaqua',greninjabattlebond:'greninjabond',meowsticmale:'meowstic',meowsticfemale:'meowsticf',meowsticmalemega:'meowsticmmega',meowsticfemalemega:'meowsticfmega',indeedeemale:'indeedee',indeedeefemale:'indeedeef',basculegionmale:'basculegion',basculegionfemale:'basculegionf',aegislashshield:'aegislash',gourgeistaverage:'gourgeist',lycanrocmidday:'lycanroc',toxtricityamped:'toxtricity',palafinzero:'palafin',tatsugiricurly:'tatsugiri'};
const getSpecies=x=>{const k=id(x),s=dex.species.get(k);return s.exists?s:dex.species.get(speciesAliases[k]||k);};
export function normalizeTeam(team){
 if(!Array.isArray(team)||!team.length||team.length>6)throw Error('1~6마리 파티 필요');
 return team.map(t=>{
  const s=getSpecies(t.species);if(!s.exists)throw Error('종 ID 확인: '+t.species);
  const moves=(t.moves||[]).map(x=>{const m=resolveMove(x);if(!m.exists)throw Error('기술 ID 확인: '+x);return m.name;});
  if(!moves.length||moves.length>4)throw Error('기술 1~4개 필요: '+s.name);
  const a=t.ability?dex.abilities.get(t.ability):dex.abilities.get(s.abilities['0']);if(!a.exists)throw Error('특성 확인: '+t.ability);
  const item=t.item?dex.items.get(t.item):null;if(item&&!item.exists)throw Error('도구 확인: '+t.item);
  const nature=dex.natures.get(t.nature||'Serious');if(!nature.exists)throw Error('성격 확인: '+t.nature);
  const evs={hp:0,atk:0,def:0,spa:0,spd:0,spe:0,...(t.evs||{})};for(const k in evs)if(!['hp','atk','def','spa','spd','spe'].includes(k)||!Number.isInteger(evs[k])||evs[k]<0||evs[k]>32)throw Error('육성 수치 확인');
  if(Object.values(evs).reduce((a,b)=>a+b,0)>66)throw Error('육성 SP 합계 66 이하');
  return {species:s.name,name:s.name,ability:a.name,item:item?.name||'',moves,level:50,nature:nature.name,evs,ivs:{hp:31,atk:31,def:31,spa:31,spd:31,spe:31},gender:t.gender||'',shiny:false,happiness:255};
 });
}
const CUSTOM='gen9championscustomgame',REG='gen9championsbssregmd';
export function validate(team){const t=normalizeTeam(team);try{return new TeamValidator(REG,dex).validateTeam(t)||[];}catch(e){return ['커뮤니티 검증 오류: '+e.message];}}
export function createBattle(a,b,{seed=[1,2,3,4],strict=false}={}){
 const order=(mine,foe)=>{const chosen=selectRoster(mine,foe);return strict?[...chosen,...mine.filter(m=>!chosen.includes(m))]:chosen;};
 if(strict){const problems=[...validate(a),...validate(b)];if(problems.length)throw Error(problems.join('; '));}
 const t1=normalizeTeam(order(a,b)),t2=normalizeTeam(order(b,a));
 const battle=new Battle({formatid:strict?REG:CUSTOM,seed,strictChoices:true,p1:{name:'내 팀',team:t1},p2:{name:'상대 팀',team:t2},send:()=>{}},dex);
 if(battle.p1?.activeRequest?.teamPreview||battle.p2?.activeRequest?.teamPreview){const first=t=>Array.from({length:Math.min(3,t.length)},(_,i)=>i+1).join('');battle.makeChoices('team '+first(t1),'team '+first(t2));}
 battle.sendUpdates();
 return battle;
}
export function legal(battle,i){
 if(battle.ended)return [];
 const side=battle.sides[i],r=side.activeRequest;
 if(!r||r.wait)return [''];
 if(r.teamPreview)return ['team '+Array.from({length:side.pokemon.length},(_,j)=>j+1).join('')];
 const switches=side.pokemon.flatMap((p,j)=>!p.fainted&&!p.isActive&&p.hp>0?['switch '+(j+1)]:[]);
 if(r.forceSwitch)return switches.length?switches:['pass'];
 const a=r.active?.[0];if(!a)return [''];
 const moves=[];
 for(let j=0;j<(a.moves||[]).length;j++){const m=a.moves[j];if(m.disabled)continue;moves.push('move '+(j+1));if(a.canMegaEvo)moves.push('move '+(j+1)+' mega');if(a.canMegaEvoX)moves.push('move '+(j+1)+' megax');if(a.canMegaEvoY)moves.push('move '+(j+1)+' megay');}
 if(!a.trapped)moves.push(...switches);
 return moves.length?moves:['move 1'];
}
export function step(battle,a,b){
 if(battle.ended)return;
 if(!legal(battle,0).includes(a)||!legal(battle,1).includes(b))throw Error('현재 요청에 없는 행동');
 battle.makeChoices(a,b);
 battle.sendUpdates();
}
const value=(b,i)=>{
 if(b.ended)return b.winner===b.sides[i].name?1000:b.winner===b.sides[1-i].name?-1000:0;
 const side=s=>s.pokemon.reduce((v,p)=>v+(p.fainted?0:40+60*p.hp/Math.max(1,p.maxhp)-(p.status?10:0)+Object.values(p.boosts||{}).reduce((x,y)=>x+y*2,0)),0);
 return side(b.sides[i])-side(b.sides[1-i]);
};
export function rank(battle,i=0,budgetMs=250){
 const aa=legal(battle,i),bb=legal(battle,1-i);if(!aa.length)return [];
 const state=JSON.stringify(battle.toJSON()),deadline=Date.now()+budgetMs,rows=aa.map(a=>({action:a,count:0,mean:0,worst:10000}));
 for(let trial=0;trial<2;trial++){
  if(trial&&Date.now()>deadline)break;
  for(const row of rows)for(const b of bb){
   const copy=Battle.fromJSON(state);
   copy.send=()=>{};
   if(trial)copy.prng=new PRNG([321,432,543,654]);
   try{step(copy,i===0?row.action:b,i===0?b:row.action);const v=value(copy,i);row.count++;row.mean+=v;row.worst=Math.min(row.worst,v);}catch(e){row.count++;row.mean-=500;row.worst=Math.min(row.worst,-500);}
   copy.destroy?.();
  }
 }
 for(const r of rows){r.mean/=Math.max(1,r.count);r.score=.7*r.mean+.3*r.worst;}
 return rows.sort((a,b)=>b.score-a.score);
}
export function view(battle){
 if(!battle)return null;
 return {turn:battle.turn,ended:battle.ended,winner:battle.winner??'',weather:battle.field.weather||'',terrain:battle.field.terrain||'',request:battle.requestState,sides:battle.sides.map(s=>({name:s.name,team:s.pokemon.map(p=>({name:p.species.name,hp:p.hp,maxhp:p.maxhp,status:p.status,active:p.isActive,fainted:p.fainted,item:p.item,ability:p.ability,boosts:p.boosts})),actions:legal(battle,s.n)})),log:battle.log.slice(-35)};
}
// Fast automatic preview: all combinations of three and all possible leads,
// using move/type metadata. Full effect engine runs after preview selection.
export function selectRoster(mine,foe){
 if(mine.length<=3)return mine.slice();
 const a=normalizeTeam(mine),b=normalizeTeam(foe);
 const attack=(m,t)=>{const s=dex.species.get(m.species),d=dex.species.get(t.species);let best=0;
  for(const raw of m.moves){const mv=dex.moves.get(raw);if(mv.category==='Status'||!mv.basePower||!dex.getImmunity(mv.type,d))continue;
   const mult=Math.pow(2,dex.getEffectiveness(mv.type,d));const stats=mv.category==='Physical'?['atk','def']:['spa','spd'];
   const p=mv.basePower*(mv.accuracy===true?1:mv.accuracy/100)*(s.types.includes(mv.type)?1.5:1)*mult*(s.baseStats[stats[0]]+20)/(d.baseStats[stats[1]]+20)/(d.baseStats.hp+75);
   best=Math.max(best,p);
  }return best;
 };
 const matrix=a.map(m=>b.map(t=>Math.min(4,attack(m,t))-Math.min(4,attack(t,m))));let best=null;
 for(let i=0;i<a.length;i++)for(let j=i+1;j<a.length;j++)for(let k=j+1;k<a.length;k++){const ids=[i,j,k];const vals=b.map((_,x)=>Math.max(...ids.map(y=>matrix[y][x])));const cover=vals.reduce((x,y)=>x+y,0)/vals.length,worst=Math.min(...vals);
  for(const lead of ids){const leadAvg=matrix[lead].reduce((x,y)=>x+y,0)/b.length;const score=.65*cover+.25*worst+.1*leadAvg;if(!best||score>best.score)best={score,ids:[lead,...ids.filter(x=>x!==lead)]};}}
 return best.ids.map(i=>mine[i]);
}
