import com.rankone.core.*;
import java.io.*;
import java.util.*;
import java.awt.Color;import java.awt.GradientPaint;import java.awt.Graphics2D;import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.zip.ZipFile;
class PreviewRepairTest {
 static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);System.out.println("PASS "+msg);}
 static PreviewGeometry.Rows layout(int w,int h,double x0,double y0,double scale){
  int[] px=new int[w*h];Arrays.fill(px,0xff201925);
  for(int i=0;i<6;i++){
   int x=(int)((x0+.04*scale)*w),end=(int)((x0+.31*scale)*w);
   int rx=(int)((x0+.81*scale)*w),rend=(int)((x0+.97*scale)*w);
   int yy=(int)((y0+(.28+i*.073)*scale)*h),bottom=(int)((y0+(.344+i*.073)*scale)*h);
   for(int y=yy;y<bottom;y++){for(int j=x;j<end;j++)px[y*w+j]=0xff5752c8;for(int j=rx;j<rend;j++)px[y*w+j]=0xffae174e;}
  }return PreviewGeometry.fromBands(px,w,h);
 }
 public static void main(String[] args)throws Exception{
  for(double scale:new double[]{1,.8,.69}){
   var g=layout(360,320,(1-scale)/2,(1-scale)/2,scale);
   check(g!=null&&Math.abs(g.pitch()-.073*scale)<.006,"scaled paired card geometry "+scale);
   check(Math.abs(g.rightIcon()-((1-scale)/2+.8756*scale))<.012,"opponent icon coordinate follows card "+scale);
  }
  String a="app/src/main/assets/generated/";Dex d=new Dex(new FileInputStream(a+"species.tsv"),new FileInputStream(a+"moves.tsv"));d.loadForms(new FileInputStream(a+"catalog.tsv"));
  BattleTracker t=new BattleTracker(d);t.seedOwn(List.of("303","445","730","908","6","778"));
  t.update(List.of(new BattleTracker.Line("입치트",.09,.29,.1,.03),new BattleTracker.Line("한카리아스",.09,.38,.1,.03)),true);
  check(t.phase==Observation.Phase.PREVIEW&&t.beforeActive(),"visual preview prevents OCR from inventing active members");
  if(args.length==0)return;
  try(ZipFile z=new ZipFile(args[0])){
   String root="assets/generated/vision/";
   var v=SpeciesVision.read(z.getInputStream(z.getEntry(root+"index.bin")),d.baseSpecies,d.species.keySet());
   var refs=v.refs.stream().filter(r->r.view.startsWith("champions-icon")).toList();var icons=new SpeciesVision(refs,d.baseSpecies);
   int exact=0,accepted=0,total=0;
   for(String id:List.of("24","983","407","569","904","545","6","445","730","908","778","303")){
    BufferedImage sprite=ImageIO.read(z.getInputStream(z.getEntry(root+"sprites/champions-icon/"+id+".png")));
    for(int dim:new int[]{26,40,56}){
     int size=dim+8;BufferedImage card=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
     Graphics2D g=card.createGraphics();g.setPaint(new GradientPaint(0,0,new Color(185,15,73),0,size,new Color(126,10,65)));g.fillRect(0,0,size,size);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.drawImage(sprite,4,4,dim,dim,null);g.dispose();
     var r=icons.search(PreviewSprite.describe(card.getRGB(0,0,size,size,null,0,size),size,size,true),Set.of());
     total++;if(!r.candidates.isEmpty()&&icons.base(r.candidates.get(0).id).equals(id))exact++;
     if(r.id()!=null){check(icons.base(r.id()).equals(id),"no wrong confident match "+id+" "+dim);accepted++;}
    }
   }
   System.out.println("Synthetic rescaled original menu icons: correct top-1 "+exact+"/"+total+", confident "+accepted+"/"+total);check(exact>=total*8/10&&accepted>=total/2,"sprite regression quality floor");
  }
 }
}
