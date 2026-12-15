#!/usr/bin/env python3
"""Build encyclopedia plus Champions version-group 32 learnsets from pinned PokéAPI CSV.
No copyrighted art. General data is not a guarantee of exact game patch behavior.
"""
import argparse,csv,json,pathlib,hashlib,collections
p=argparse.ArgumentParser()
p.add_argument("csv_dir",type=pathlib.Path)
p.add_argument("output",type=pathlib.Path)
p.add_argument("--snapshot",required=True)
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
learn=collections.defaultdict(set)
for r in rows("pokemon_moves"):
    if r["version_group_id"]==group and r["move_id"] in ids:learn[r["pokemon_id"]].add(ids[r["move_id"]])
champion_moves=set().union(*learn.values()) if learn else set()
seed_moves={r[0]:r for r in csv.reader((root/"app/src/main/assets/moves.tsv").open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
seed_species={r[0]:r for r in csv.reader((root/"app/src/main/assets/species.tsv").open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
move_rows=[];all_move_meta=[]
for r in all_moves:
    ident=r["identifier"]; name=label(move_names,r["id"],ident)
    all_move_meta.append([r["id"],ident,name,r["type_id"],r["power"],r["accuracy"],r["pp"],r["priority"],r["damage_class_id"],"champions-learnset" if ident in champion_moves else "reference"])
    if r["type_id"] not in TYPE_KO or r["damage_class_id"] not in ("1","2","3"):continue
    power=int(r["power"] or 0);accuracy=int(r["accuracy"] or 0);priority=int(r["priority"] or 0);pp=int(r["pp"] or 0)
    category={"1":"X","2":"P","3":"S"}[r["damage_class_id"]]
    effect="unsupported";old=seed_moves.get(ident)
    if old and old[2]==TYPE_KO[r["type_id"]] and old[3]==category and [int(v) for v in old[4:7]]==[power,accuracy,priority]:effect=old[8]
    move_rows.append([ident,name,TYPE_KO[r["type_id"]],category,power,accuracy,priority,pp,effect])
known={m[0]:m for m in move_rows};supported={m[0] for m in move_rows if m[8]!="unsupported"}
species_rows=[];catalog=[];skipped=[];legals=[];training_count=0
for r in rows("pokemon"):
    i=r["id"];base=r["species_id"]; ident=r["identifier"]
    if set(stat.get(i,{}))!={1,2,3,4,5,6} or not types[i]:skipped.append(i);continue
    is_default=r["is_default"]=="1"
    name=label(species_names,base,ident)
    if not is_default:name+=" ("+ident+")"
    available=i in learn and not any(x in ident for x in ("-gmax","-totem","-eternamax"))
    # The current public PokeAPI version group is not proof of exact M-D legality.
    base_name=species_info.get(base,{}).get("identifier","")
    # M-D cross-check at species level; form legality still unverified.
    availability=("champions-mega-candidate" if "-mega" in ident else "champions-m-d-candidate" if base_name in md_species else "champions-data") if available else "reference"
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
manifest={"source":"PokéAPI CSV","snapshot":a.snapshot,"version_group":int(group),"national_species_1_1025":1025,"national_species_total":len(national),"species_and_battle_forms":len(species_rows),"visual_form_records":len(forms),"all_move_records":len(all_move_meta),"engine_move_records":len(move_rows),"champions_data_forms":len(legals),"md_species_intersection_forms":sum(r[7]=="champions-m-d-candidate" for r in species_rows),"mega_data_candidates":sum(r[7]=="champions-mega-candidate" for r in species_rows),"champions_data_moves":len(champion_moves),"learnset_entries":sum(map(len,learn.values())),"supported_baseline_move_effects":len(supported),"forms_with_training_moves":training_count,"regulation_verified":False,"legal_note":"version-group candidates cross-checked with community M-D species list; exact forms, items, move effects and stats not officially proven","skipped_rows":skipped}
(out/"manifest.json").write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding="utf-8")
print(json.dumps(manifest,ensure_ascii=False,indent=2))
