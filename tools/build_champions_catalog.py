#!/usr/bin/env python3
"""Build encyclopedia plus Champions version-group 32 learnsets from pinned PokéAPI CSV.
No copyrighted art. General data is not a guarantee of exact game patch behavior.
"""
import argparse,csv,json,pathlib,hashlib,collections,re
p=argparse.ArgumentParser()
p.add_argument("csv_dir",type=pathlib.Path)
p.add_argument("output",type=pathlib.Path)
p.add_argument("--snapshot",required=True)
p.add_argument("--showdown-dir",type=pathlib.Path,required=True)
a=p.parse_args(); src=a.csv_dir; out=a.output;out.mkdir(parents=True,exist_ok=True)
root=pathlib.Path(__file__).resolve().parents[1]
def rows(n):
    with (src/(n+".csv")).open(encoding="utf-8",newline="") as f:yield from csv.DictReader(f)
def names(n,key):
    d=collections.defaultdict(dict)
    for r in rows(n):
        if r["local_language_id"] in ("1","3","9"):
            d[r[key]][r["local_language_id"]]=r.get("name","")
    return d
def label(d,k,fallback):
    return d[k].get("3") or d[k].get("9") or fallback
def val(x):return str(x).replace("\t"," ").replace("\r"," ").replace("\n"," ")
def write(n,data):
    with (out/n).open("w",encoding="utf-8",newline="") as f:
        for row in data:f.write("\t".join(map(val,row))+"\n")
versions={r["identifier"]:r["id"] for r in rows("version_groups")}
group=versions["champions"]
assert group=="32",group
TYPE_KO={str(i+1):x for i,x in enumerate(["노말","격투","비행","독","땅","바위","벌레","고스트","강철","불꽃","물","풀","전기","에스퍼","얼음","드래곤","악","페어리"])}
move_names=names("move_names","move_id"); species_names=names("pokemon_species_names","pokemon_species_id")
ability_names=names("ability_names","ability_id"); item_names=names("item_names","item_id")
species_info={r["id"]:r for r in rows("pokemon_species")}
md_species=set(" ".join(x for x in (root/"tools/md_roster.txt").read_text().splitlines() if not x.startswith("#")).split())
stat=collections.defaultdict(dict)
for r in rows("pokemon_stats"):stat[r["pokemon_id"]][int(r["stat_id"])]=int(r["base_stat"])
types=collections.defaultdict(list)
for r in rows("pokemon_types"):
    if r["type_id"] in TYPE_KO:types[r["pokemon_id"]].append((int(r["slot"]),TYPE_KO[r["type_id"]]))
ability_map=collections.defaultdict(list)
for r in rows("pokemon_abilities"):ability_map[r["pokemon_id"]].append(label(ability_names,r["ability_id"],r["ability_id"]))
all_moves=list(rows("moves")); ids={r["id"]:r["identifier"] for r in all_moves}
def sid(s):return re.sub(r"[^a-z0-9]","",s.lower())
def blocks(path):
    text=path.read_text(encoding="utf-8")
    found=list(re.finditer(r"(?m)^\t([A-Za-z0-9_]+):\s*\{",text))
    return {m.group(1):text[m.end():found[i+1].start() if i+1<len(found) else len(text)] for i,m in enumerate(found)}
formats=blocks(a.showdown_dir/"formats-data.ts")
show_learn=blocks(a.showdown_dir/"learnsets.ts")
show_moves=blocks(a.showdown_dir/"moves.ts")
pokes=list(rows("pokemon"))
# Showdown uses compact identifiers and several default-form names differ.
special={"taurospaldeacombatbreed":"taurospaldeacombat","taurospaldeablazebreed":"taurospaldeablaze","taurospaldeaaquabreed":"taurospaldeaaqua","greninjabattlebond":"greninjabond","meowsticmale":"meowstic","meowsticfemale":"meowsticf","meowsticmalemega":"meowsticmmega","meowsticfemalemega":"meowsticfmega","indeedeemale":"indeedee","indeedeefemale":"indeedeef","basculegionmale":"basculegion","basculegionfemale":"basculegionf","aegislashshield":"aegislash","gourgeistaverage":"gourgeist","lycanrocmidday":"lycanroc","toxtricityamped":"toxtricity","palafinzero":"palafin","tatsugiricurly":"tatsugiri"}
move_map={sid(r["identifier"]):r["identifier"] for r in all_moves}
# Known naming difference across the upstream data sets.
if "vicegrip" in move_map:move_map["visegrip"]=move_map["vicegrip"]
if "visegrip" in move_map:move_map["vicegrip"]=move_map["visegrip"]
eligible=set();battle_only_ids={r["pokemon_id"] for r in rows("pokemon_forms") if r.get("is_battle_only")=="1"};learn=collections.defaultdict(set);missing_move_ids=set();missing_format_ids=[]
for r in pokes:
    key=sid(r["identifier"]);basekey=sid(species_info.get(r["species_id"],{}).get("identifier",""))
    key=special.get(key,key)
    if key not in formats and r["is_default"]=="1" and basekey in formats:key=basekey
    # A few explicitly recognized cosmetic variants share the base entry in the community mod.
    if key not in formats and (r["identifier"] in {"meowstic-female","maushold-family-of-three","palafin-hero","mimikyu-busted","morpeko-hangry","squawkabilly-blue-plumage","squawkabilly-yellow-plumage","squawkabilly-white-plumage"}) and basekey in formats:key=basekey
    if key not in formats:missing_format_ids.append(r["identifier"]);continue
    body=formats[key]
    if re.search(r'isNonstandard:\s*["\'](?:Past|CAP|Custom|Future|Unobtainable|LGPE|Gigantamax)["\']',body) or 'tier: "Illegal"' in body:continue
    if any(x in r["identifier"] for x in ("-gmax","-totem","-eternamax")):continue
    eligible.add(r["id"])
    # Empty entries often inherit base form learnset. Mega/other battle forms aren't separate party members.
    srcblock=show_learn.get(special.get(sid(r["identifier"]),sid(r["identifier"])),show_learn.get(key,""))
    if not re.search(r"(?m)^\t\t\t\w+:",srcblock):
        srcblock=show_learn.get(basekey,"")
    for mo in re.findall(r"(?m)^\t\t\t([a-z0-9]+):\s*\[",srcblock):
        if 'isNonstandard: "Past"' in show_moves.get(mo,""):continue
        if mo in move_map:learn[r["id"]].add(move_map[mo])
        else:missing_move_ids.add(mo)
champion_moves=set().union(*learn.values()) if learn else set()
seed_moves={r[0]:r for r in csv.reader((root/"app/src/main/assets/moves.tsv").open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
seed_species={r[0]:r for r in csv.reader((root/"app/src/main/assets/species.tsv").open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
move_rows=[];all_move_meta=[]
for r in all_moves:
    ident=r["identifier"]; name=label(move_names,r["id"],ident)
    all_move_meta.append([r["id"],ident,name,r["type_id"],r["power"],r["accuracy"],r["pp"],r["priority"],r["damage_class_id"],"champions-learnset" if ident in champion_moves else "reference"])
    if r["type_id"] not in TYPE_KO or r["damage_class_id"] not in ("1","2","3"):continue
    power=int(r["power"] or 0);accuracy=int(r["accuracy"] or 0);priority=int(r["priority"] or 0);pp=int(r["pp"] or 0)
    # Numeric Champion mod overrides (no executable TS evaluated).
    patch=show_moves.get(sid(ident),"") if ident in champion_moves else ""
    def override(field,original):
        m=re.search(r"(?m)^\t\t"+field+r":\s*(\d+|true),",patch)
        return (100 if m.group(1)=="true" else int(m.group(1))) if m else original
    power=override("basePower",power);accuracy=override("accuracy",accuracy);priority=override("priority",priority);pp=override("pp",pp)
    category={"1":"X","2":"P","3":"S"}[r["damage_class_id"]]
    effect="unsupported";old=seed_moves.get(ident)
    if old and old[2]==TYPE_KO[r["type_id"]] and old[3]==category and [int(v) for v in old[4:7]]==[power,accuracy,priority]:effect=old[8]
    move_rows.append([ident,name,TYPE_KO[r["type_id"]],category,power,accuracy,priority,pp,effect])
known={m[0]:m for m in move_rows};supported={m[0] for m in move_rows if m[8]!="unsupported"}
species_rows=[];catalog=[];skipped=[];legals=[];training_count=0
for r in pokes:
    i=r["id"];base=r["species_id"]; ident=r["identifier"]
    if set(stat.get(i,{}))!={1,2,3,4,5,6} or not types[i]:skipped.append(i);continue
    is_default=r["is_default"]=="1"
    name=label(species_names,base,ident)
    if not is_default:name+=" ("+ident+")"
    available=i in eligible and not any(x in ident for x in ("-gmax","-totem","-eternamax"))
    # The current public PokeAPI version group is not proof of exact M-D legality.
    base_name=species_info.get(base,{}).get("identifier","")
    # M-D cross-check at species level; form legality still unverified.
    availability=("champions-mega-candidate" if "-mega" in ident else "champions-battle-form" if i in battle_only_ids or ident in {"palafin-hero","mimikyu-busted","morpeko-hangry","aegislash-blade"} else "champions-m-d-candidate") if available else "reference"
    candidates=(learn.get(i,set()) & supported)
    training=[m for m in seed_species.get(i,["","","","","","", ""])[6].split(",") if m in candidates]
    # Prioritize damaging native-type options, then other supported moves.
    native={t for _,t in types[i]}
    order=sorted(candidates-set(training),key=lambda m:(known[m][2] not in native, known[m][4]==0,-known[m][4],m))
    training=(training+order)[:4]
    if available:legals.append(i)
    if training:training_count+=1
    species_rows.append([i,name,ident,",".join(t for _,t in sorted(types[i])),",".join(str(stat[i][n]) for n in range(1,7)),",".join(ability_map[i]),",".join(training),availability])
    info=species_info.get(base,{})
    catalog.append([i,base,name,species_names[base].get("9",ident),species_names[base].get("1",""),ident,info.get("generation_id",""),info.get("evolves_from_species_id",""),info.get("is_legendary",""),info.get("is_mythical",""),int(is_default),availability])
forms=[]
for r in rows("pokemon_forms"):
    forms.append([r["id"],r["pokemon_id"],r["identifier"],r.get("form_identifier",""),r.get("is_default",""),r.get("is_battle_only",""),r.get("is_mega",""),r.get("introduced_in_version_group_id","")])
write("species.tsv",species_rows);write("moves.tsv",move_rows);write("catalog.tsv",catalog);write("forms.tsv",forms);write("move_catalog.tsv",all_move_meta)
write("learnsets.tsv",((i,",".join(sorted(v & set(known)))) for i,v in sorted(learn.items())))
write("champions_moves.tsv",([x] for x in sorted(champion_moves)))
write("abilities.tsv",([r["id"],r["identifier"],label(ability_names,r["id"],r["identifier"])] for r in rows("abilities")))
write("items.tsv",([r["id"],r["identifier"],label(item_names,r["id"],r["identifier"])] for r in rows("items")))
write("mechanics.tsv",[["mega","champions","1"],["gigantamax","reference-only","0"],["terastal","reference-only","0"]])
write("tera_types.tsv",([t,"reference-only"] for t in list(TYPE_KO.values())+["스텔라"]))
# Expect every national species 1 through 1025 in the general catalog.
national={int(r[1]) for r in catalog if r[10]==1}
missing=sorted(set(range(1,1026))-national)
if missing:raise SystemExit("Missing national dex IDs: "+str(missing))
if len(learn)<100 or len(champion_moves)<100:raise SystemExit("Champions learnsets are incomplete")
manifest={"source":"PokéAPI CSV and Pokémon Showdown Champions mod (community-maintained)","showdown_snapshot":"dd7a835cdc34cc02cbbfbc5c2e5dd6e21179ed24","snapshot":a.snapshot,"version_group":int(group),"national_species_1_1025":1025,"national_species_total":len(national),"species_and_battle_forms":len(species_rows),"visual_form_records":len(forms),"all_move_records":len(all_move_meta),"engine_move_records":len(move_rows),"champions_data_forms":len(legals),"selectable_champions_data_forms":sum(r[7]=="champions-m-d-candidate" for r in species_rows),"mega_data_candidates":sum(r[7]=="champions-mega-candidate" for r in species_rows),"champions_data_moves":len(champion_moves),"learnset_entries":sum(map(len,learn.values())),"supported_baseline_move_effects":len(supported),"forms_with_training_moves":training_count,"regulation_verified":False,"unmatched_showdown_move_ids":sorted(missing_move_ids),"unmatched_format_ids":missing_format_ids,"legal_note":"community Showdown data candidates, not officially validated; numeric move overrides applied where detected; actual game behavior and form restrictions remain unproven","skipped_rows":skipped}
(out/"manifest.json").write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding="utf-8")
print(json.dumps(manifest,ensure_ascii=False,indent=2))
