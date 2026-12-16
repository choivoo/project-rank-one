package com.rankone.mobile;
import android.content.Context;import android.content.res.AssetManager;
import android.graphics.*;import android.util.LruCache;import android.view.*;import android.widget.*;
import com.rankone.core.TypeChart;
/** Uses source PNGs from the private reference pack. No network or placeholder claimed as official. */
final class AtlasIcons {
 private static final int[] POKEAPI={1,10,11,13,12,15,2,4,5,3,14,7,6,8,16,17,9,18};
 private static final LruCache<String,Bitmap> cache=new LruCache<>(120);
 static int typeId(String name){try{return POKEAPI[TypeChart.index(name)];}catch(Exception e){return 0;}}
 static Bitmap type(AssetManager a,String name){int id=typeId(name);if(id==0)return null;String key="type:"+id;Bitmap b=cache.get(key);if(b!=null)return b;try(var in=a.open("generated/vision/types/"+id+".png")){b=BitmapFactory.decodeStream(in);if(b!=null)cache.put(key,b);return b;}catch(Exception e){return null;}}
 static Bitmap pokemon(AssetManager a,String id){String key="poke:"+id;Bitmap b=cache.get(key);if(b!=null)return b;b=VisualStore.sprite(a,id);if(b!=null){int w=b.getWidth(),h=b.getHeight();if(Math.max(w,h)>128){float s=128f/Math.max(w,h);Bitmap scaled=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(w*s)),Math.max(1,Math.round(h*s)),true);if(scaled!=b)b.recycle();b=scaled;}cache.put(key,b);}return b;}
 static int dp(Context c,int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
 static void addImage(LinearLayout row,Bitmap bitmap,String description,int size){if(bitmap==null)return;Context c=row.getContext();ImageView image=new ImageView(c);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setContentDescription(description);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(c,size),dp(c,size));p.rightMargin=dp(c,4);row.addView(image,p);}
 static void addType(LinearLayout row,String name,int size){addImage(row,type(row.getContext().getAssets(),name),name+" 타입 아이콘",size);}
 static int countTypes(AssetManager a){int n=0;for(String type:TypeChart.TYPES)if(type(a,type)!=null)n++;return n;}
}
