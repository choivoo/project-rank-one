#!/usr/bin/env python3
"""Generate conservative simulation metadata from pinned licensed PokéAPI data.
Not a claim of Champions patch accuracy. Unmodeled rules are explicitly blocked."""
import csv,json,pathlib,collections
root=pathlib.Path(__file__).resolve().parents[1]
src=root/'upstream-data/csv';out=root/'app/src/main/assets/generated'
def read(n):
 path=src/(n+'.csv')
 if not path.exists():path=root/'tools/data'/(n+'.csv')
 return list(csv.DictReader(path.open(encoding='utf8')))
moves={r['identifier']:r for r in read('moves')}
meta={r['move_id']:r for r in read('move_meta')}
stats=collections.defaultdict(list)
for r in read('move_meta_stat_changes'):stats[r['move_id']].append((int(r['stat_id'])-1,int(r['change'])))
ail={r['id']:r['identifier'] for r in read('move_meta_ailments')}
champ=set((out/'champions_moves.tsv').read_text().split())
# Known mechanics supported in the independent training simulator. Unsupported special
# mechanics stay available in the encyclopedia, never as an automatically simulated action.
simple_effects=set(map(str,[1,2,3,4,5,6,7,11,17,18,21,25,30,32,33,34,44,45,49,50,51,52,53,54,55,59,60,61,62,63,67,68,69,70,71,72,73,74,77,88,104,109,139,140,141,168,183,199,201,203,205,206,207,209,210,212,213,219,230,254,263,269,274,275,276,277,289,291,296,297,309,329,349,365,372,396,397,405,412,358,466,469,470]))
special={}
def add(tag,names):
 for n in names.split():special[n]=tag
add('protect','protect detect spiky-shield kings-shield baneful-bunker')
add('weather-rain','rain-dance');add('weather-sun','sunny-day');add('weather-sand','sandstorm');add('weather-snow','snowscape')
add('terrain-electric','electric-terrain');add('terrain-grass','grassy-terrain');add('terrain-psychic','psychic-terrain');add('terrain-misty','misty-terrain')
add('reflect','reflect');add('screen','light-screen');add('tailwind','tailwind');add('trick-room','trick-room')
add('rocks','stealth-rock');add('spikes','spikes');add('toxic-spikes','toxic-spikes');add('web','sticky-web')
add('clear-hazards','rapid-spin mortal-spin');add('defog','defog');add('haze','haze');add('clear-smog','clear-smog')
add('pivot','u-turn volt-switch flip-turn');add('force-switch','roar whirlwind circle-throw dragon-tail')
add('sucker','sucker-punch');add('fakeout','fake-out');add('first-only','first-impression')
add('rest','rest');add('roost','roost');add('weather-heal','synthesis moonlight morning-sun')
add('leech-seed','leech-seed');add('fixed-level','seismic-toss night-shade');add('half-hp','super-fang');add('facade','facade');add('psyshock','psyshock');add('body-press','body-press');add('foul-play','foul-play');add('weather-ball','weather-ball');add('hex','hex');add('venoshock','venoshock');add('acrobatics','acrobatics');add('freeze-dry','freeze-dry');add('always-crit','flower-trick');add('self-ko','explosion self-destruct');add('break-screens','brick-break psychic-fangs');add('recharge','hyper-beam blast-burn hydro-cannon frenzy-plant giga-impact rock-wrecker meteor-assault')
add('knock-off','knock-off');add('fixed-two','dragon-darts twin-beam');add('maxhp-recoil','steel-beam');add('recover','recover milk-drink slack-off')
add('charge-turn','solar-beam solar-blade');add('yawn','yawn');add('taunt','taunt');add('encore','encore');add('substitute','substitute');add('wish','wish')
add('plain','kowtow-cleave jet-punch aqua-cutter earthquake surf thunder hurricane blizzard boomburst petal-blizzard brutal-swing snipe-shot pollen-puff water-shuriken charge-beam clanging-scales flare-blitz skitter-smack cross-poison')
add('aqua-ring','aqua-ring');add('aurora-veil','aurora-veil');add('belly-drum','belly-drum');add('pain-split','pain-split');add('psych-up','psych-up');add('strength-sap','strength-sap');add('endeavor','endeavor');add('topsy-turvy','topsy-turvy');add('memento','memento');add('gravity','gravity');add('magnet-rise','magnet-rise')
# Newer move rows have no upstream meta; only explicit effects with known simple rules.
modern={
 'wave-crash':{'drain':-33},'headlong-rush':{'changes':'2:-1,4:-1','self':1},
 'armor-cannon':{'changes':'2:-1,4:-1','self':1},'make-it-rain':{'changes':'3:-1','self':1},
 'torch-song':{'changes':'3:1','self':1},'aqua-step':{'changes':'5:1','self':1},
 'trailblaze':{'changes':'5:1','self':1},'pounce':{'changes':'5:-1'},'chilling-water':{'changes':'1:-1'},
 'lumina-crash':{'changes':'4:-2'},'bitter-blade':{'drain':50},'psyshield-bash':{'changes':'2:1','self':1},
 'shelter':{'changes':'2:2','self':1},'tidy-up':{'changes':'1:1,5:1','self':1,'tag':'defog'},
 'double-shock':{},'ice-spinner':{'tag':'clear-terrain'},'stone-axe':{'tag':'rocks'},'ceaseless-edge':{'tag':'spikes'},
 'supercell-slam':{'tag':'crash'},'matcha-gotcha':{'drain':50,'ailment':'burn','ailment_chance':20},
 'mortal-spin':{'tag':'clear-hazards','ailment':'poison','ailment_chance':100},
 'aqua-cutter':{'crit_rate':1},'upper-hand':{'tag':'unsupported'}
}
# Avoid silent approximation for complex effects. These remain calculation-only or unmodeled.
excluded=set('burn-up double-shock glare growth roost king-s-shield spiky-shield kings-shield baneful-bunker shelter follow-me rage-powder sparkling-aria future-sight rapid-spin mortal-spin tidy-up glaive-rush'.split())
# explicit handlers take precedence; supported effects with known approximation are labeled modeled, not official.
# 1.0 RC2: every Champions candidate move gets an explicit engine handler (Battle.java, keyed by
# move id). Generic metadata columns below are cleaned so the generic path never double-applies or
# applies a conditional effect unconditionally; conditional/complex parts live in Java.
flagnames={r['id']:r['identifier'] for r in read('move_flags')}
flags=collections.defaultdict(list)
for r in read('move_flag_map'):flags[r['move_id']].append(flagnames[r['move_flag_id']])
explicit=set(champ)
# PokéAPI has no flag rows for many Gen 8/9 moves; fill from Showdown move flags (same pinned
# Champions commit) only when upstream rows are empty.
CPM='contact protect mirror';PM='protect mirror'
late_flags={'dire-claw':CPM,'psyshield-bash':CPM,'stone-axe':CPM,'raging-fury':PM,'wave-crash':CPM,'mountain-gale':PM,
 'headlong-rush':CPM+' punch','barb-barrage':PM,'bitter-malice':PM,'shelter':'snatch','triple-arrows':PM,'infernal-parade':PM,
 'ceaseless-edge':CPM,'axe-kick':CPM,'last-respects':PM,'lumina-crash':PM,'order-up':'protect','jet-punch':CPM+' punch',
 'spicy-extract':PM+' reflectable','population-bomb':CPM,'ice-spinner':CPM,'glaive-rush':CPM,'revival-blessing':'heal',
 'salt-cure':PM,'mortal-spin':CPM,'kowtow-cleave':CPM,'flower-trick':PM,'torch-song':PM+' sound authentic','aqua-step':CPM+' dance',
 'raging-bull':CPM,'make-it-rain':PM,'pounce':CPM,'trailblaze':CPM,'chilling-water':PM,'twin-beam':PM,'rage-fist':CPM+' punch',
 'armor-cannon':PM,'bitter-blade':CPM+' heal','double-shock':CPM,'gigaton-hammer':PM,'comeuppance':CPM,'aqua-cutter':PM,
 'matcha-gotcha':PM+' defrost heal','syrup-bomb':PM+' ballistics','electro-shot':'charge '+PM,'fickle-beam':PM,'hard-press':CPM,
 'dragon-cheer':'authentic','alluring-voice':PM+' sound authentic','temper-flare':CPM,'supercell-slam':CPM,
 'psychic-noise':PM+' sound authentic','upper-hand':CPM,'decorate':'authentic','tidy-up':'snatch'}
fix={
 'triple-arrows':dict(changes='2:-1',self=0,stat_chance=50,flinch_chance=30,crit_rate=1),
 'mountain-gale':dict(flinch_chance=30),'axe-kick':dict(ailment='confusion',ailment_chance=30),'infernal-parade':dict(ailment='burn',ailment_chance=30),
 'barb-barrage':dict(ailment='poison',ailment_chance=50),'bitter-malice':dict(changes='1:-1',self=0,stat_chance=100),
 'upper-hand':dict(flinch_chance=100),'sky-attack':dict(flinch_chance=30,crit_rate=1),
 'electro-shot':dict(changes='',stat_chance=0),'meteor-beam':dict(changes='',stat_chance=0,ailment='none',ailment_chance=0),
 'syrup-bomb':dict(changes='',stat_chance=0),'stockpile':dict(changes='',stat_chance=0),'clangorous-soul':dict(changes='',stat_chance=0,healing=0),
 'no-retreat':dict(changes='',stat_chance=0),'growth':dict(changes='',stat_chance=0),'magnetic-flux':dict(changes='',stat_chance=0),
 'stuff-cheeks':dict(changes='',stat_chance=0),'aromatic-mist':dict(changes='',stat_chance=0),'coaching':dict(changes='',stat_chance=0),
 'decorate':dict(changes='',stat_chance=0),'parting-shot':dict(changes='',stat_chance=0),'heal-pulse':dict(healing=0),'swallow':dict(healing=0),
 'burning-jealousy':dict(ailment='none',ailment_chance=0),'alluring-voice':dict(ailment='none',ailment_chance=0),
 'dire-claw':dict(ailment='none',ailment_chance=0),'tri-attack':dict(ailment='none',ailment_chance=0),'scale-shot':dict(min_hits=2,max_hits=5),
 'population-bomb':dict(min_hits=1,max_hits=1),'triple-axel':dict(min_hits=1,max_hits=1),'beat-up':dict(min_hits=1,max_hits=1),
}
rows=[];counts=collections.Counter();cc=collections.Counter()
for line in (out/'moves.tsv').read_text(encoding='utf8').splitlines():
 i,name,t,kind,power,accuracy,prio,pp,old=line.split('\t');power=int(power)
 r=moves[i];m=meta.get(r['id'],{});a=ail.get(m.get('meta_ailment_id','0'),'none');ch=stats[r['id']]
 category=m.get('meta_category_id','');ef=r['effect_id'];tag=special.get(i,'plain')
 changes=','.join(f'{k}:{v}' for k,v in ch);self_target=int(r['target_id'] in {'7','13'} or category=='7')
 base_chance=int(m.get('stat_chance') or 0)
 if changes and base_chance==0:base_chance=int(r['effect_chance'] or 100)
 rr={'drain':int(m.get('drain') or 0),'healing':int(m.get('healing') or 0),'crit_rate':int(m.get('crit_rate') or 0),'flinch_chance':int(m.get('flinch_chance') or 0),'ailment':a,'ailment_chance':int(m.get('ailment_chance') or 0),'changes':changes,'self':self_target,'stat_chance':base_chance,'min_hits':int(m.get('min_hits') or 1),'max_hits':int(m.get('max_hits') or 1)}
 if i in modern:
  rr.update(modern[i]);tag=rr.get('tag',tag)
  if rr['changes'] and not rr['stat_chance']:rr['stat_chance']=100
 if i=='toxic':rr.update(ailment='toxic',ailment_chance=100)
 if i=='thunder-wave':rr.update(ailment='paralysis',ailment_chance=100)
 if kind=='X' and rr['ailment']!='none' and rr['ailment_chance']==0:rr['ailment_chance']=100
 if i=='rest':rr.update(ailment='none',ailment_chance=0,healing=0)
 if i in {'recover','milk-drink','slack-off'}:rr['healing']=50
 if i=='roost':rr['healing']=50
 if i=='yawn':rr.update(ailment='none',ailment_chance=0)
 if i in {'leech-seed','protect','detect','spiky-shield','kings-shield','baneful-bunker'}:rr.update(ailment='none',ailment_chance=0)
 if tag=='fixed-two':rr.update(min_hits=2,max_hits=2)
 if i=='fake-out':rr['flinch_chance']=100
 if i=='aqua-ring':rr.update(ailment='none',ailment_chance=0)
 if i in {'pain-split','psych-up','strength-sap','topsy-turvy','memento','belly-drum','aurora-veil'}:rr.update(ailment='none',ailment_chance=0)
 if i=='rapid-spin':rr.update(changes='5:1',self=1,stat_chance=100)
 if i=='mortal-spin':rr.update(ailment='poison',ailment_chance=100)
 if any(k<1 or k>7 for k,v in ch): changes=''
 known=(i in special or (ef in simple_effects and (kind!='X' or category in {'1','2','3'})) or i in modern)
 if i in excluded and i not in {'roost','rapid-spin','mortal-spin','tidy-up','shelter'}:known=False
 if rr['ailment'] not in {'none','paralysis','sleep','freeze','burn','poison','toxic','confusion'}:known=False
 if tag in {'unsupported','charge-turn','gravity','magnet-rise','endeavor'}:known=False
 if kind!='X' and power<=0 and tag not in {'fixed-level','half-hp','weather-ball'}:known=False
 if i in {'glare','growth'}:known=False
 if i in explicit and not known:
  # Previously estimate/unmodeled Champions candidates: explicit Java handler (tag x).
  if rr['ailment'] not in {'none','paralysis','sleep','freeze','burn','poison','toxic','confusion'}:rr.update(ailment='none',ailment_chance=0)
  rr.update(fix.get(i,{}))
  if tag!='protect':tag='x'
  known=True
 # Showdown patch overrides may alter effects: simulation remains marked approximate.
 mode='modeled' if known else 'estimate' if power>0 and kind!='X' else 'unmodeled'
 if i in champ:cc[mode]+=1
 counts[mode]+=1
 fields=[i,mode,tag,rr['ailment'],rr['ailment_chance'],rr['changes'],rr['self'],rr['stat_chance'],rr['drain'],rr['healing'],rr['crit_rate'],rr['flinch_chance'],rr['min_hits'],rr['max_hits'],','.join(flags.get(r['id'],[]) or late_flags.get(i,'').split()),r['target_id']]
 rows.append('\t'.join(map(str,fields)))
# Species weight (kg) and gender ratio for weight-based moves and Attract.
pk={r['identifier']:r for r in read('pokemon')};gr={r['id']:r['gender_rate'] for r in read('pokemon_species')}
wrows=[]
for line in (out/'species.tsv').read_text(encoding='utf8').splitlines():
 p=line.split('\t');x=pk.get(p[2])
 if x:wrows.append(f"{p[0]}\t{int(x['weight'])/10:g}\t{gr.get(x['species_id'],'4')}")
(out/'weights.tsv').write_text('\n'.join(wrows)+'\n',encoding='utf8')
(out/'move_rules.tsv').write_text('\n'.join(rows)+'\n',encoding='utf8')
# Update training kits to include all modeled moves, prioritizing native attacks,
# one supporting move and coverage. Keep existing builds where valid.
rules={line.split('\t')[0]:line.split('\t')[1] for line in rows}
movesmeta={r.split('\t')[0]:r.split('\t') for r in (out/'moves.tsv').read_text().splitlines()}
learn={r.split('\t')[0]:set(r.split('\t')[1].split(',')) for r in (out/'learnsets.tsv').read_text().splitlines()}
species=[]
for row in (out/'species.tsv').read_text().splitlines():
 p=row.split('\t');opts=[m for m in learn.get(p[0],[]) if rules.get(m)=='modeled' and m in movesmeta]
 old=[m for m in p[6].split(',') if m in opts]
 opts.sort(key=lambda m:(movesmeta[m][3]=='X',movesmeta[m][2] not in p[3].split(','),-int(movesmeta[m][4])*int(movesmeta[m][5]),m))
 chosen=old[:]
 for m in opts:
  if m not in chosen and len(chosen)<4:chosen.append(m)
 p[6]=','.join(chosen);species.append('\t'.join(p))
(out/'species.tsv').write_text('\n'.join(species)+'\n',encoding='utf8')
manifest=json.loads((out/'manifest.json').read_text())
manifest['move_rules_coverage']=dict(counts);manifest['champions_move_rules_coverage']=dict(cc);manifest['forms_with_training_moves']=sum(bool(r.split('\t')[6]) for r in species)
manifest['simulation_note']='Conservative modeled training rules; not full battle fidelity. Estimate/unmodeled rules excluded from action execution.'
(out/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
print('all',counts,'champions',cc)
