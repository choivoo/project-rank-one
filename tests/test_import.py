import csv,pathlib,tempfile,subprocess,json
root=pathlib.Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as temp:
    d=pathlib.Path(temp);out=d/"out"
    def write(name,header,rows):
        with (d/(name+".csv")).open("w",newline="",encoding="utf-8") as f:
            w=csv.writer(f);w.writerow(header);w.writerows(rows)
    write("type_names",["type_id","local_language_id","name"],[[11,3,"물"]])
    write("move_names",["move_id","local_language_id","name"],[[57,3,"파도타기"]])
    write("pokemon_species_names",["pokemon_species_id","local_language_id","name"],[[730,3,"누리레느"]])
    write("ability_names",["ability_id","local_language_id","name"],[[67,3,"급류"]])
    write("pokemon_stats",["pokemon_id","stat_id","base_stat"],[[730,i,x] for i,x in enumerate([80,74,74,126,116,60],1)])
    write("pokemon_types",["pokemon_id","type_id","slot"],[[730,11,1],[730,18,2]])
    write("pokemon_abilities",["pokemon_id","ability_id"],[[730,67]])
    write("moves",["id","identifier","type_id","damage_class_id","power","accuracy","priority","pp"],[[57,"surf",11,3,90,100,0,15]])
    write("pokemon_moves",["pokemon_id","version_group_id","move_id"],[[730,25,57],[730,24,57]])
    write("pokemon",["id","identifier","species_id","is_default"],[[730,"primarina",730,1]])
    subprocess.run(["python3",str(root/"tools/import_pokeapi_csv.py"),str(d),str(out),"--version-group","25"],check=True)
    m=json.loads((out/"manifest.json").read_text())
    assert m["species_and_forms"]==1 and m["moves"]==1 and m["learnset_entries"]==1
    assert m["champions_legal"] is False
    assert "누리레느\tprimarina\t물,페어리" in (out/"species.tsv").read_text()
    assert "surf" in (out/"learnsets.tsv").read_text()
    print("PASS importer fixture (synthetic, not a full data import)")
