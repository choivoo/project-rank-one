import com.rankone.core.SpeciesVision;
import java.io.*;import java.nio.file.*;import java.util.*;import java.awt.image.BufferedImage;import javax.imageio.ImageIO;
public class BuildVisionIndex {
 static int[] pixels(BufferedImage im){return im.getRGB(0,0,im.getWidth(),im.getHeight(),null,0,im.getWidth());}
 static byte[] feat(BufferedImage im,boolean flip){return SpeciesVision.describe(pixels(im),im.getWidth(),im.getHeight(),flip);}
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]),assets=Path.of(args[1]);Map<String,String> bases=new HashMap<>();Set<String> ids=new LinkedHashSet<>();
  for(String line:Files.readAllLines(assets.resolve("species.tsv")))if(!line.isBlank())ids.add(line.split("\t")[0]);
  for(String line:Files.readAllLines(assets.resolve("catalog.tsv"))){String[] a=line.split("\t");if(a.length>2)bases.put(a[0],a[1]);}
  List<SpeciesVision.Ref> refs=new ArrayList<>();Set<String> covered=new TreeSet<>();Map<String,Path> eval=new LinkedHashMap<>();int raw=0,packed=0,championsIcons=0;boolean privateImages="1".equals(System.getenv("RANKONE_PRIVATE_IMAGES"));Path privateDir=assets.resolve("vision/sprites");
  String[] paths={"other/official-artwork/","other/official-artwork/shiny/","","shiny/","back/","back/shiny/","other/home/","other/home/shiny/","female/","shiny/female/","back/female/","back/shiny/female/","other/home/female/","other/home/shiny/female/","versions/generation-ix/champions/icons/","versions/generation-ix/champions/icons/shiny/","versions/generation-ix/scarlet-violet/icons/"};
  String[] views={"art","art-shiny","front","front-shiny","back","back-shiny","home","home-shiny","female","female-shiny","back-female","back-female-shiny","home-female","home-female-shiny","champions-icon","champions-icon-shiny","sv-icon"};
  for(String id:ids)for(int k=0;k<paths.length;k++){
   Path p=root.resolve(paths[k]+id+".png");if(!Files.isRegularFile(p))continue;BufferedImage im=ImageIO.read(p.toFile());if(im==null)continue;
   byte[] a=feat(im,false),b=feat(im,true);if(a==null)continue;
   if(privateImages&&(k>=14||k>=2&&k<=5||k>=8&&k<=11||k==0&&!Files.isRegularFile(root.resolve(id+".png"))||k==6&&!Files.isRegularFile(root.resolve(id+".png"))||k==1&&!Files.isRegularFile(root.resolve(id+".png"))&&!Files.isRegularFile(root.resolve("other/official-artwork/"+id+".png")))){
    // Every available root sprite variant for indexed forms; fallback original artwork/home where root missing.
    Path dest=privateDir.resolve(views[k]).resolve(id+".png");Files.createDirectories(dest.getParent());Files.copy(p,dest,StandardCopyOption.REPLACE_EXISTING);packed++;if(k==14)championsIcons++;
   }
   refs.add(new SpeciesVision.Ref(id,views[k],a));if(b!=null&&!Arrays.equals(a,b))refs.add(new SpeciesVision.Ref(id,views[k]+"-mirror",b));raw++;covered.add(id);eval.putIfAbsent(id,p);
  }
  List<String> missing=new ArrayList<>();for(int i=1;i<=1025;i++)if(!covered.contains(""+i))missing.add(""+i);
  if(!missing.isEmpty())throw new IllegalStateException("Missing national species "+missing);
  if(privateImages&&championsIcons==0)throw new IllegalStateException("Champions menu icons missing");
  if(privateImages){for(int i=1;i<=1025;i++){String id=""+i;boolean exists=false;for(String view:views)if(Files.isRegularFile(privateDir.resolve(view).resolve(id+".png"))){exists=true;break;}if(!exists)throw new IllegalStateException("Private original sprite missing: "+id);}}

  SpeciesVision index=new SpeciesVision(refs,bases);
  int exact=0,transformedTop5=0,accepted=0,correctAccepted=0,forms=0,queries=0;
  long start=System.nanoTime();
  for(int i=1;i<=1025;i++){String id=""+i;BufferedImage im=ImageIO.read(eval.get(id).toFile());
   SpeciesVision.Result r=index.search(feat(im,false),Set.of());if(!r.candidates.isEmpty()&&index.base(r.candidates.get(0).id).equals(id))exact++;
   // A deterministic re-render (downsample, translate, flat contrasting background).
   int w=im.getWidth(),h=im.getHeight();double scale=Math.min(1,100.0/Math.max(w,h));int tw=Math.max(4,(int)(w*scale)),th=Math.max(4,(int)(h*scale));
   BufferedImage dst=new BufferedImage(tw+16,th+16,BufferedImage.TYPE_INT_ARGB);var g=dst.createGraphics();g.setColor(new java.awt.Color(242,245,249));g.fillRect(0,0,dst.getWidth(),dst.getHeight());g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(im,5,9,tw,th,null);g.dispose();
   var q=index.search(feat(dst,false),Set.of());queries++;if(q.candidates.stream().anyMatch(c->index.base(c.id).equals(id)))transformedTop5++;
   if(q.confident){accepted++;if(index.base(q.id()).equals(id))correctAccepted++;}if(q.formAmbiguous)forms++;
  }
  long ms=(System.nanoTime()-start)/1000000;
  Path pack=assets.resolve("vision");Files.createDirectories(pack);
  SpeciesVision.write(Files.newOutputStream(pack.resolve("index.bin")),refs);
  StringBuilder miss=new StringBuilder();for(String id:ids)if(!covered.contains(id)){if(miss.length()>0)miss.append(',');miss.append('"').append(id).append('"');}
  String report="{\n  \"national_species\":1025,\n  \"battle_form_ids\":"+covered.size()+",\n  \"source_images_processed\":"+raw+",\n  \"private_original_sprites\":"+packed+",\n  \"champions_menu_icons\":"+championsIcons+",\n  \"feature_vectors\":"+refs.size()+",\n  \"missing_form_ids\":["+miss+"],\n  \"reference_top1_species\":"+exact+",\n  \"transformed_queries\":"+queries+",\n  \"transformed_top5_species\":"+transformedTop5+",\n  \"accepted_queries\":"+accepted+",\n  \"correct_accepted_species\":"+correctAccepted+",\n  \"ambiguous_form_queries\":"+forms+",\n  \"desktop_test_ms\":"+ms+",\n  \"note\":\"Reference image and transformed reference tests only, not live game accuracy\"\n}\n";
  Files.writeString(pack.resolve("coverage.json"),report);System.out.println(report);
  if(exact<1000||transformedTop5<850||accepted<100||correctAccepted*100<accepted*95)throw new IllegalStateException("Reference quality gate failed");
 }
}
