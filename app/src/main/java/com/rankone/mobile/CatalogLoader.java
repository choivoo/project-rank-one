package com.rankone.mobile;
import android.content.res.AssetManager;
import com.rankone.core.Dex;
import java.io.*;
public final class CatalogLoader{
 public static Dex load(AssetManager a)throws IOException{
  // Only fall back when generated assets are absent, not when existing generated data is corrupt.
  try(InputStream marker=a.open("generated/manifest.json")){}catch(FileNotFoundException e){return new Dex(a.open("species.tsv"),a.open("moves.tsv"));}
  Dex d=new Dex(a.open("generated/species.tsv"),a.open("generated/moves.tsv"));
  d.loadLearnsets(a.open("generated/learnsets.tsv"));d.loadChampionMoves(a.open("generated/champions_moves.tsv"));d.loadRules(a.open("generated/move_rules.tsv"));d.loadForms(a.open("generated/catalog.tsv"));d.loadNames(a.open("generated/abilities.tsv"),d.abilities);d.loadNames(a.open("generated/items.tsv"),d.items);d.loadWeights(a.open("generated/weights.tsv"));return d;
 }
}
