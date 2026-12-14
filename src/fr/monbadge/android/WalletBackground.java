package fr.monbadge.android;

import android.animation.ValueAnimator;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

final class WalletBackground extends Drawable {
    private final Bitmap marble;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF area = new RectF();
    private final float[] tint = {218, .56f, .22f};
    WalletBackground(Resources resources) {
        marble = BitmapFactory.decodeResource(resources, R.drawable.marble);
    }
    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        boolean motion = ValueAnimator.areAnimatorsEnabled() && getCallback() instanceof View
                && ((View)getCallback()).isShown() && ((View)getCallback()).getWindowVisibility()==View.VISIBLE;
        double phase = motion ? SystemClock.uptimeMillis()*Math.PI/95000 : 0;
        float scale = 1.18f*Math.max((float)bounds.width()/marble.getWidth(), (float)bounds.height()/marble.getHeight());
        float w=scale*marble.getWidth(), h=scale*marble.getHeight();
        float x=(bounds.width()-w)*(.5f+.31f*(float)Math.sin(phase));
        float y=(bounds.height()-h)*(.5f+.34f*(float)Math.cos(phase));
        area.set(x,y,x+w,y+h);
        tint[0]=236+28*(float)Math.sin(phase*.5);
        canvas.drawColor(Color.HSVToColor(tint));
        paint.setAlpha(133);
        canvas.drawBitmap(marble,null,area,paint);
        canvas.drawColor(0x6309051a);
        if(motion)scheduleSelf(frame,SystemClock.uptimeMillis()+66);
    }
    private final Runnable frame=this::invalidateSelf;
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
