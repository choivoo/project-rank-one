import com.rankone.core.HudPlacement;
public class HudPlacementTest {
 public static void main(String[] a){
  check(HudPlacement.adjacent(1800,1200,1200,0,1800,1200),HudPlacement.LEFT,1200,0);
  check(HudPlacement.adjacent(1800,1200,0,0,650,1200),HudPlacement.RIGHT,1150,0);
  check(HudPlacement.adjacent(1000,1800,0,1100,1000,1800),HudPlacement.TOP,1000,700);
  check(HudPlacement.adjacent(1000,1800,0,0,1000,600),HudPlacement.BOTTOM,1000,0);
  check(HudPlacement.adjacent(1800,1200,0,0,1800,1200),HudPlacement.NONE,0,0);
  check(HudPlacement.adjacent(1800,1200,400,400,1000,900),HudPlacement.NONE,0,0);
  System.out.println("PASS adjacent game HUD placement, four sides plus full/floating fallback");
 }
 static void check(HudPlacement.Pane p,int side,int width,int bottom){if(p.side()!=side||p.width()!=width||p.bottomInset()!=bottom)throw new AssertionError(p);}
}
