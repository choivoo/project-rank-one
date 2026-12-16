'use strict';
(()=> {
 const E=globalThis.RankOneEngine,C=globalThis.RankOneCatalog,$=id=>document.getElementById(id);
 if(!E||!C){$('status').textContent='정밀 엔진 번들 누락 · 새 APK 빌드 필요';return;}
 const norm=x=>String(x??'').toLowerCase().replace(/[\s\p{P}]/gu,'');
 const lookup=(x,list)=>{const y=norm(x);return list.find(m=>norm(m.id)===y||norm(m.ko)===y||norm(m.en)===y)||null;};
 const esc=x=>String(x??'').replace(/[&<>"']/g,ch=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
 for(const [key,list] of [['species',C.species],['moves',C.moves],['abilities',C.abilities],['items',C.items]])$(key+'-list').innerHTML=list.map(x=>'<option value="'+esc(x.ko)+'">'+esc(x.en||x.id)+'</option>').join('');
 const natureMap={'노력':'Hardy','외로움':'Lonely','용감':'Brave','고집':'Adamant','개구쟁이':'Naughty','대담':'Bold','온순':'Docile','무사태평':'Relaxed','장난꾸러기':'Impish','촐랑':'Lax','겁쟁이':'Timid','성급':'Hasty','성실':'Serious','명랑':'Jolly','천진난만':'Naive','조심':'Modest','의젓':'Mild','냉정':'Quiet','수줍음':'Bashful','덜렁':'Rash','차분':'Calm','얌전':'Gentle','건방':'Sassy','신중':'Careful','변덕':'Quirky'};
 const koNature=x=>Object.keys(natureMap).find(k=>natureMap[k]===x)||x;
 const typeIds={Normal:1,Fighting:2,Flying:3,Poison:4,Ground:5,Rock:6,Bug:7,Ghost:8,Steel:9,Fire:10,Water:11,Grass:12,Electric:13,Psychic:14,Ice:15,Dragon:16,Dark:17,Fairy:18};
 function typeIcon(t){const id=typeIds[t];return id?`<img src="../generated/vision/types/${id}.png" width="17" height="17" alt="" style="vertical-align:middle;margin-right:4px">`:'';}
 const typeKo={Normal:'노말',Fire:'불꽃',Water:'물',Electric:'전기',Grass:'풀',Ice:'얼음',Fighting:'격투',Poison:'독',Ground:'땅',Flying:'비행',Psychic:'에스퍼',Bug:'벌레',Rock:'바위',Ghost:'고스트',Dragon:'드래곤',Dark:'악',Steel:'강철',Fairy:'페어리'};
 const statusKo={brn:'화상',par:'마비',slp:'잠듦',psn:'독',tox:'맹독',frz:'얼음'};
 const phaseKo={move:'기술 선택',switch:'교체 선택',teampreview:'선출',wait:'대기'};
 const fieldKo={raindance:'비',sunnyday:'쾌청',sandstorm:'모래바람',snow:'눈',electricterrain:'일렉트릭필드',grassyterrain:'그래스필드',mistyterrain:'미스트필드',psychicterrain:'사이코필드'};
 const defaultOwn=[
  {species:'mawile',moves:['playrough','knockoff','suckerpunch','swordsdance'],ability:'intimidate',item:'mawilite'},
  {species:'garchomp',moves:['scaleshot','earthquake','rocktomb','stealthrock'],ability:'roughskin',item:'habanberry'},
  {species:'primarina',moves:['aquajet','sparklingaria','moonblast','calmmind'],ability:'torrent',item:'sitrusberry'},
  {species:'meowscarada',moves:['flowertrick','knockoff','tripleaxel','thunderpunch'],ability:'protean',item:'lifeorb'},
  {species:'charizard',moves:['flamethrower','solarbeam','dragonpulse','roost'],ability:'blaze',item:'charizarditey'},
  {species:'mimikyu',moves:['playrough','shadowsneak','curse','trickroom'],ability:'disguise',item:'fairyfeather'}
 ];
 const defaultEnemy=[{species:'gengar',moves:['shadow-ball','sludge-bomb','nasty-plot','focus-blast'],ability:'cursed-body'},{species:'dragonite',moves:['extreme-speed','dragon-dance','earthquake','dragon-claw'],ability:'multiscale'},{species:'azumarill',moves:['play-rough','aqua-jet','liquidation','belly-drum'],ability:'huge-power'}];
 function field(key,label,value,list=''){return '<label>'+esc(label)+'</label><input data-key="'+key+'" '+(list?'list="'+list+'"':'')+' value="'+esc(value??'')+'" autocomplete="off">';}
 function setForm(id,team){$(id).innerHTML=team.map((r,i)=>'<div class="slot"><h3>슬롯 '+(i+1)+'</h3>'+field('species','포켓몬',lookup(r.species,C.species)?.ko||r.species,'species-list')+field('moves','기술 (쉼표로 1~4개)',(r.moves||[]).map(x=>lookup(x,C.moves)?.ko||x).join(', '))+ '<button class="quiet suggest" type="button">습득 가능한 기술 확인</button><p class="suggestions"></p>'+ '<div class="pair">'+field('ability','특성',lookup(r.ability,C.abilities)?.ko||r.ability,'abilities-list')+field('item','도구',lookup(r.item,C.items)?.ko||r.item,'items-list')+'</div>'+field('nature','성격 (한국어 또는 영문)',koNature(r.nature||'Serious'))+field('points','육성 SP: HP/공/방/특공/특방/스피드',[r.evs?.hp||0,r.evs?.atk||0,r.evs?.def||0,r.evs?.spa||0,r.evs?.spd||0,r.evs?.spe||0].join(','))+'</div>').join('');
  $(id).querySelectorAll('.suggest').forEach(b=>b.onclick=()=>{const slot=b.closest('.slot'),s=lookup(slot.querySelector('[data-key=species]').value,C.species);slot.querySelector('.suggestions').textContent=s?(C.learnsets[s.id]||[]).map(id=>lookup(id,C.moves)?.ko||id).join(' · '):'종 이름을 확인하세요.';});
 }
 function readForm(id){return [...$(id).querySelectorAll('.slot')].map(s=>{
   const get=k=>s.querySelector('[data-key='+k+']').value.trim();const sp=lookup(get('species'),C.species);
   const moves=get('moves').split(',').map(x=>x.trim()).filter(Boolean).map(x=>{const z=lookup(x,C.moves);if(!z)throw Error('520개 후보 목록에서 기술 확인: '+x);return z.id;});
   const p=get('points').split(',').map(Number);if(p.length!==6||p.some(x=>!Number.isInteger(x)||x<0||x>32))throw Error('SP는 0~32의 정수 6개를 쉼표로 입력');
   if(p.reduce((a,b)=>a+b,0)>66)throw Error('SP 합계 66 이하 (커뮤니티 규칙 기준)');
   return {species:sp?.en||get('species'),moves,ability:lookup(get('ability'),C.abilities)?.id||get('ability'),item:lookup(get('item'),C.items)?.id||get('item'),nature:natureMap[get('nature')]||get('nature')||'Serious',evs:Object.fromEntries(['hp','atk','def','spa','spd','spe'].map((k,i)=>[k,p[i]]))};
  });}
 let saved=null;try{saved=JSON.parse(localStorage.getItem('rankone-precision-team'));}catch{}
 setForm('own',saved?.own||defaultOwn);setForm('enemy',saved?.enemy||defaultEnemy);
 globalThis.rankOnePrefill=payload=>{if(!payload?.own?.length||!payload?.enemy?.length||saved)return;try{setForm('own',payload.own);setForm('enemy',payload.enemy);}catch(e){$('errors').textContent=e.message;}};
 const cov=E.coverage(C.moves.map(x=>x.id));$('coverage').textContent='실제 모듈 연결 '+cov.filter(x=>x.exists).length+'/'+cov.length+' · '+E.VERSION;
 $('status').textContent='정밀 엔진 준비 완료';
 $('search').oninput=renderSearch;
 function renderSearch(){const q=norm($('search').value);const found=C.moves.filter(m=>!q||norm(m.ko).includes(q)||norm(m.id).includes(q)).slice(0,24);
  $('results').innerHTML=found.map(x=>{const m=E.resolveMove(x.id);return '<div class="unit"><b>'+esc(x.ko)+'</b> <small>'+esc(x.id)+'</small><p>'+typeIcon(m.type)+esc(typeKo[m.type]||m.type)+' / '+esc(({Physical:'물리',Special:'특수',Status:'변화'})[m.category]||m.category)+' · 위력 '+m.basePower+' · 명중 '+esc(m.accuracy)+' · PP '+m.pp+' · 우선도 '+m.priority+' · 대상 '+esc(m.target)+'</p></div>';}).join('')||'<p>검색 결과 없음</p>';}
 renderSearch();
 let instance=null,mode='human',running=false,stopped=false,timer=null,revision=0,steps=0,recorded=false;
 function record(){if(recorded||!instance)return;recorded=true;try{const history=JSON.parse(localStorage.getItem('rankone-precision-history')||'[]');history.unshift({date:new Date().toISOString(),turn:instance.turn,outcome:instance.ended?(instance.winner||'무승부'):'중지',log:instance.log.slice(-300)});localStorage.setItem('rankone-precision-history',JSON.stringify(history.slice(0,20)));showHistory();}catch{}}
 function showHistory(){try{const h=JSON.parse(localStorage.getItem('rankone-precision-history')||'[]');$('history').textContent=h.length?h.map(x=>x.date+' · '+x.outcome+' · '+x.turn+'턴\n'+x.log.join('\n')).join('\n\n'):'아직 기록 없음';}catch{}}
 showHistory();
 const moveKo=x=>lookup(x,C.moves)?.ko||x;const speciesKo=x=>lookup(x,C.species)?.ko||x;
 function actionLabel(i,a){if(!a)return '대기';const s=instance.sides[i];if(a.startsWith('move ')){const j=Number(a.split(' ')[1])-1,m=s.activeRequest?.active?.[0]?.moves?.[j];return moveKo(m?.id||m?.move||a)+(a.includes('mega')?' + 메가진화':'');}if(a.startsWith('switch ')){const p=s.pokemon[Number(a.split(' ')[1])-1];return speciesKo(p?.species?.name||a)+' 교체';}return a;}
 function render(){
  const v=E.view(instance);if(!v)return;$('status').textContent=v.ended?'배틀 종료':stopped?'정지 · 추가 행동 없음':running?'자동 진행 중':'대기 · 턴 '+v.turn;
  $('state').innerHTML='<p>턴 '+v.turn+' · 단계 '+esc(phaseKo[v.request]||v.request)+' · 날씨 '+esc(fieldKo[v.weather]||v.weather||'없음')+' · 필드 '+esc(fieldKo[v.terrain]||v.terrain||'없음')+'</p><div class="grid">'+v.sides.map((s,i)=>'<div><h3>'+esc(s.name)+'</h3>'+s.team.map(p=>'<div class="unit"><span class="'+(p.active?'active':'')+'">'+(p.active?'▶ ':'')+esc(speciesKo(p.name))+'</span> · '+p.hp+'/'+p.maxhp+' '+esc(statusKo[p.status]||p.status||'')+'<div class="hp '+(i?'foe':'')+'"><div style="width:'+Math.max(0,100*p.hp/p.maxhp)+'%"></div></div></div>').join('')+'</div>').join('')+'</div>'+(v.ended?'<h2>'+esc(v.winner||'무승부')+'</h2>':'');
  $('log').textContent=v.log.join('\n');$('pause').textContent=running?'일시정지':'재개';$('pause').disabled=v.ended||stopped||mode==='human';$('one').disabled=v.ended||stopped||running;$('stop').disabled=v.ended||stopped;
  $('turnActions').replaceChildren();if(mode==='human'&&!v.ended&&!stopped){for(const a of E.legal(instance,0)){const b=document.createElement('button');b.textContent=actionLabel(0,a);b.onclick=()=>tick(a);$('turnActions').append(b);}}
 }
 function choose(i){const r=E.rank(instance,i,230);return r[0]?.action??E.legal(instance,i)[0]??'';}
 function tick(human){if(!instance||instance.ended||stopped)return;const expected=revision;try{let a=human!==undefined?human:choose(0),b=choose(1);if(expected!==revision)return;$('decision').textContent='내 행동 '+actionLabel(0,a)+' · 상대 '+actionLabel(1,b);E.step(instance,a,b);steps++;render();if(instance.ended||steps>=180){running=false;stopped=!instance.ended;record();render();if(steps>=180&&!instance.ended)$('status').textContent='연습 단계 상한 도달 · 중지';return;}if(running)timer=setTimeout(()=>tick(),300);}catch(ex){running=false;stopped=true;revision++;record();render();$('status').textContent='실행 중지: '+ex.message;}}
 function begin(auto){try{const own=readForm('own'),enemy=readForm('enemy');localStorage.setItem('rankone-precision-team',JSON.stringify({own,enemy}));instance=E.createBattle(own,enemy,{strict:$('rules').value==='strict',seed:[Math.floor(Date.now()/1000)%65536,2,3,4]});mode=auto?'auto':'human';steps=0;stopped=false;recorded=false;revision++;$('setup').hidden=true;$('battle').hidden=false;running=auto;$('errors').textContent='';render();if(auto)timer=setTimeout(()=>tick(),200);}catch(e){$('errors').textContent=e.message;}}
 for(const [id,button] of [['own','own-add'],['enemy','enemy-add']])$(button).onclick=()=>{try{const team=readForm(id);if(team.length>=6){$('errors').textContent='최대 6마리';return;}setForm(id,[...team,{species:'',moves:[],ability:'',item:''}]);}catch(e){$('errors').textContent=e.message;}};
 $('auto').onclick=()=>begin(true);$('human').onclick=()=>begin(false);
 $('check').onclick=()=>{try{const p=[...E.validate(readForm('own')),...E.validate(readForm('enemy'))];$('errors').textContent=p.length?p.join(' / '):'커뮤니티 M-D 세트 검사 통과';}catch(e){$('errors').textContent=e.message;}};
 $('pause').onclick=()=>{if(!instance||stopped||instance.ended||mode!=='auto')return;clearTimeout(timer);revision++;running=!running;render();if(running)timer=setTimeout(()=>tick(),150);};
 $('one').onclick=()=>tick();$('stop').onclick=()=>{clearTimeout(timer);revision++;running=false;stopped=true;record();render();$('status').textContent='긴급 정지 · 추가 행동 없음';};
 $('reset').onclick=()=>{clearTimeout(timer);revision++;running=false;record();instance?.destroy?.();instance=null;$('battle').hidden=true;$('setup').hidden=false;$('status').textContent='정밀 엔진 준비 완료';};
})();
