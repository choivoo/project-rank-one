#!/usr/bin/env python3
"""Convert a user-provided PokeAPI CSV snapshot. No network access; imported data
is encyclopedia-only unless effects and format legality are separately verified."""
import argparse,csv,json,pathlib,hashlib
p=argparse.ArgumentParser()
p.add_argument("csv_directory",type=pathlib.Path)
p.add_argument("destination",type=pathlib.Path)
p.add_argument("--version-group",type=int,required=True,help="Explicit dataset version_group_id; not Champions legality.")
a=p.parse_args()
src=a.csv_directory
dst=a.destination
dst.mkdir(parents=True,exist_ok=True)
def rows(n):
    with (src/(n+".csv")).open(encoding="utf-8",newline="") as f:return list(csv.DictReader(f))
def names(n,idkey,fallback=None):
    result={}
    for r in rows(n):
        if r["local_language_id"] in ("3","9"):
            result.setdefault(r[idkey],{})[r["local_language_id"]]=r["name"]
    return result
def clean(x):return str(x).replace("\t"," ").replace("\n"," ").replace("\r"," ")
def write(n,items):
    with (dst/n).open("w",encoding="utf-8",newline="") as f:
        for row in items:f.write("\t".join(map(clean,row))+"\n")
def lookup(d,i,default):
    n=d.get(i,{})
    return n.get("3") or n.get("9") or default
type_names=names("type_names","type_id")
move_names=names("move_names","move_id")
species_names=names("pokemon_species_names","pokemon_species_id")
ability_names=names("ability_names","ability_id")
TYPE_KO={str(i+1):x for i,x in enumerate(["노말","격투","비행","독","땅","바위","벌레","고스트","강철","불꽃","물","풀","전기","에스퍼","얼음","드래곤","악","페어리"])}
stats={}
for r in rows("pokemon_stats"):
    stats.setdefault(r["pokemon_id"],{})[int(r["stat_id"])]=int(r["base_stat"])
types={}
for r in rows("pokemon_types"):
    if r["type_id"] in TYPE_KO:types.setdefault(r["pokemon_id"],[]).append((int(r["slot"]),TYPE_KO[r["type_id"]]))
abilities={}
for r in rows("pokemon_abilities"):
    abilities.setdefault(r["pokemon_id"],[]).append(lookup(ability_names,r["ability_id"],r["ability_id"]))
move_rows=[]
seed_file=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/assets/moves.tsv"
seed={r[0]:r for r in csv.reader(seed_file.open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
move_ids={}
for r in rows("moves"):
    if r["type_id"] not in TYPE_KO or r["damage_class_id"] not in ("1","2","3"):continue
    key=r["identifier"];move_ids[r["id"]]=key
    # Imported metadata is NOT implemented battle behavior; retain only an explicitly
    # matching local training effect when power, accuracy, priority agree.
    power=int(r["power"] or 0);accuracy=int(r["accuracy"] or 0);priority=int(r["priority"] or 0);pp=int(r["pp"] or 0)
    category={"1":"X","2":"P","3":"S"}[r["damage_class_id"]]
    effect="unsupported"
    old=seed.get(key)
    if old and old[2]==TYPE_KO[r["type_id"]] and old[3]==category and [int(v) for v in old[4:7]]==[power,accuracy,priority]:effect=old[8]
    move_rows.append([key,lookup(move_names,r["id"],key),TYPE_KO[r["type_id"]],category,power,accuracy,priority,pp,effect])
learn={}
for r in rows("pokemon_moves"):
    if int(r["version_group_id"])==a.version_group and r["move_id"] in move_ids:
        learn.setdefault(r["pokemon_id"],set()).add(move_ids[r["move_id"]])
supported={r[0] for r in move_rows if r[8]!="unsupported"}
seed_species_file=seed_file.with_name("species.tsv")
seed_species={r[0]:r for r in csv.reader(seed_species_file.open(encoding="utf-8"),delimiter="\t") if r and not r[0].startswith("#")}
species_rows=[]; skipped=[]
for r in rows("pokemon"):
    i=r["id"]; base=r["species_id"]
    if set(stats.get(i,{}))!={1,2,3,4,5,6} or i not in types:skipped.append(i);continue
    is_default=r.get("is_default")=="1"
    # Form-specific ID stays distinct, display name is identified as unlocalized.
    name=lookup(species_names,base,r["identifier"])
    if not is_default:name+=" ("+r["identifier"]+")"
    training=[]
    if i in seed_species:training=[m for m in seed_species[i][6].split(",") if m in supported and m in learn.get(i,set())]
    species_rows.append([i,name,r["identifier"],",".join(t for _,t in sorted(types[i])),",".join(str(stats[i][n]) for n in range(1,7)),",".join(abilities.get(i,[])),",".join(training),"unknown"])
write("species.tsv",species_rows);write("moves.tsv",move_rows)
write("learnsets.tsv",((i,",".join(sorted(m))) for i,m in sorted(learn.items())))
manifest={"species_and_forms":len(species_rows),"moves":len(move_rows),"supported_training_effects":len(supported),"learnset_entries":sum(map(len,learn.values())),"version_group":a.version_group,"skipped_ids":skipped,"champions_legal":False,"source":"user provided PokeAPI CSV snapshot","sha256":{f.name:hashlib.sha256(f.read_bytes()).hexdigest() for f in sorted(src.glob("*.csv"))}}
(dst/"manifest.json").write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding="utf-8")
print(json.dumps({k:v for k,v in manifest.items() if k!="sha256"},ensure_ascii=False,indent=2))
