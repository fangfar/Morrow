package cn.courselens;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** The air behind Morrow's glass controls and opaque content. */
final class LiquidGlassStyle {
 private LiquidGlassStyle(){}

 static int airBase(boolean dark){return dark?0xff15171c:0xfff3f4f6;}
 // Shared horizon for the system icons, toolbar fades and the top of each moving page.
 static int sky(boolean dark){return dark?0xff1e2631:0xffe8eff6;}
 static Drawable air(boolean dark){return new Air(dark);}

 private static final class Air extends Drawable {
  private final boolean dark;
  private final Paint paint=new Paint(Paint.DITHER_FLAG);
  private final Shader[] lights=new Shader[3];
  private int alpha=255;

  Air(boolean dark){this.dark=dark;}

  @Override protected void onBoundsChange(Rect bounds){
   if(bounds.isEmpty())return;
   float width=bounds.width(),height=bounds.height(),reach=Math.max(width,height);
   lights[0]=glow(bounds.left+.02f*width,bounds.top+.73f*height,.52f*reach,dark?0xff25212a:0xfff1eeea);
   lights[1]=glow(bounds.left+.91f*width,bounds.top+.88f*height,.39f*reach,dark?0xff182923:0xffe3f0ea);
   // Paint this last so the side glows cannot reach the status edge in landscape.
   int top=sky(dark);
   lights[2]=new LinearGradient(0,bounds.top+.12f*height,0,bounds.top+.62f*height,top,top&0x00ffffff,Shader.TileMode.CLAMP);
  }

  private Shader glow(float x,float y,float radius,int color){
   return new RadialGradient(x,y,radius,color,color&0x00ffffff,Shader.TileMode.CLAMP);
  }

  @Override public void draw(Canvas canvas){
   Rect bounds=getBounds();
   if(bounds.isEmpty())return;
   paint.setShader(null);
   paint.setColor(airBase(dark));
   paint.setAlpha(alpha);
   canvas.drawRect(bounds,paint);
   for(Shader light:lights){
    paint.setShader(light);
    canvas.drawRect(bounds,paint);
   }
  }

  @Override public void setAlpha(int alpha){this.alpha=alpha;invalidateSelf();}
  @Override public int getAlpha(){return alpha;}
  @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
  @Override public int getOpacity(){return alpha==255?PixelFormat.OPAQUE:PixelFormat.TRANSLUCENT;}
 }
}
