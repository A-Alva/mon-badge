package fr.monbadge.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.Camera;
import android.hardware.*;
import android.os.SystemClock;
import android.view.*;

/** Native vector card. Animation never represents a door opening. */
final class CardFace extends View implements SensorEventListener {
    private final Paint p=new Paint(3);
    private final RectF rect=new RectF();
    private final Path clip=new Path();
    private final Camera camera=new Camera();
    private final BitmapShader dots;
    private float tiltX,tiltY;
    private final ValueAnimator clock=ValueAnimator.ofFloat(0,1);
    private Badge badge;
    private boolean active;
    private boolean privacy;
    private float tick;
    private long touchAt=-10000;
    private final SensorManager sensors;
    private float baseX=Float.NaN,baseY;
    private static final int[] TINT={0xffa4cef8,0xff9caeff,0xffe6bd90,0xffc7adff,0xffffb3ca};
    CardFace(Context context){
        super(context);sensors=context.getSystemService(SensorManager.class);setLayerType(View.LAYER_TYPE_SOFTWARE,null);setFocusable(true);
        Bitmap tile=Bitmap.createBitmap(10,10,Bitmap.Config.ARGB_8888);
        Canvas texture=new Canvas(tile);
        Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(0x465f6470);
        texture.drawCircle(2.5f,2.5f,.95f,ink);
        texture.drawCircle(7.5f,7.5f,.95f,ink);
        dots=new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        clock.setDuration(5400);clock.setRepeatCount(ValueAnimator.INFINITE);clock.setInterpolator(new android.view.animation.LinearInterpolator());
        clock.addUpdateListener(a->{tick=(float)a.getAnimatedValue();invalidate();});
    }
    void show(Badge b,boolean on){
        badge=b;active=on;
        setContentDescription((b==null?"Mon badge":b.name)+", "+(on?"détection active":"en pause"));updateClock();invalidate();
    }
    void passage(){
        touchAt=SystemClock.uptimeMillis();
        
        if(!clock.isRunning())clock.start();
        invalidate();
    }
    void privacy(){privacy=true;}
    private void updateClock(){if(active&&isShown()&&ValueAnimator.areAnimatorsEnabled()){if(!clock.isRunning())clock.start();}else clock.cancel();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(clock!=null)updateClock();
        if(sensors==null)return;
        sensors.unregisterListener(this);
        baseX=Float.NaN;tiltX=0;tiltY=0;
        if(visibility==VISIBLE && !privacy && ValueAnimator.areAnimatorsEnabled()){
            Sensor gravity=sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
            if(gravity==null)gravity=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if(gravity!=null)sensors.registerListener(this,gravity,SensorManager.SENSOR_DELAY_UI);
        }
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override public void onSensorChanged(SensorEvent event){
        float x=event.values[0],y=event.values[1];
        if(Float.isNaN(baseX)){baseX=x;baseY=y;}
        float targetX=Math.max(-3f,Math.min(3f,(y-baseY)*.95f));
        float targetY=Math.max(-3f,Math.min(3f,(baseX-x)*.95f));
        tiltX+=(targetX-tiltX)*.12f;
        tiltY+=(targetY-tiltY)*.12f;
        invalidate();

    }
    @Override protected void onDetachedFromWindow(){
        if(sensors!=null)sensors.unregisterListener(this);
        clock.cancel();super.onDetachedFromWindow();
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        setMeasuredDimension(width,resolveSize((int)(width*1.35f),h));
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,boolean bold){
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif"+(bold?"-medium":""),Typeface.NORMAL));c.drawText(s,x,y,p);
    }
    private float faceScale(){return Math.min(getWidth()/260f,getHeight()/374f);}
    int faceWidth(){return Math.round(222*faceScale());}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);float scale=faceScale();
        canvas.save();
        canvas.clipRect(0,0,getWidth(),getHeight());
        canvas.translate(getWidth()/2f,getHeight()/2f);
        canvas.scale(scale,scale);
        canvas.translate(tiltY*.55f,tiltX*.45f);
        camera.save();camera.rotateX(tiltX);camera.rotateY(tiltY);camera.applyToCanvas(canvas);camera.restore();
        canvas.translate(-130,-187);
        float power=active?1:.4f;
        p.setShader(null);p.setColor(Color.argb((int)(24*power),170,115,230));p.setShadowLayer(22,0,9,Color.argb((int)(75*power),175,92,245));
        rect.set(19,12,241,362);canvas.drawRoundRect(rect,25,25,p);p.clearShadowLayer();
        clip.reset();clip.addRoundRect(rect,25,25,Path.Direction.CW);canvas.save();canvas.clipPath(clip);
        p.setAlpha(255);p.setShader(new LinearGradient(15,10,330,240,new int[]{0xff08090b,0xff17181c,0xff101115,0xff070809},null,Shader.TileMode.CLAMP));canvas.drawRect(rect,p);p.setShader(null);
        p.setColor(Color.WHITE);p.setShader(dots);canvas.drawRect(rect,p);p.setShader(null);
        if(active){
            float x=-120+tick*650;
            p.setAlpha(255);p.setShader(new LinearGradient(x-65,0,x+65,180,new int[]{0x00ffffff,0x0effe6e3,0x00ffffff},null,Shader.TileMode.CLAMP));canvas.drawRect(11,12,249,362,p);p.setShader(null);
        }
        long elapsed=SystemClock.uptimeMillis()-touchAt;
        if(elapsed<1600){
            float f=elapsed/1600f;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(Color.argb((int)(200*(1-f)),198,226,255));canvas.drawCircle(240,118,20+f*240,p);p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb((int)(35*(1-f)),217,236,255));canvas.drawRect(11,12,249,362,p);
        }
        p.setStyle(Paint.Style.FILL);
        text(canvas,"CARTE MEMBRE",35,42,8,0xffd1cdd8,true);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setColor(active?0xffbeffd9:0xffa7a5a9);
        for(int r=5;r<=17;r+=6)canvas.drawArc(213-r,39-r,213+r,39+r,-42,84,false,p);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.create("serif",Typeface.BOLD));p.setTextSize(34);p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0x66c0c3b4);canvas.drawText("Mon badge",130,194,p);
        p.setColor(0xff9b9ba3);canvas.drawText("Mon badge",130,193,p);
        p.setTextAlign(Paint.Align.LEFT);
        if(!privacy&&badge!=null){
            p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextSize(11);
            String name=android.text.TextUtils.ellipsize(badge.name,new android.text.TextPaint(p),118,android.text.TextUtils.TruncateAt.END).toString();
            text(canvas,name,35,339,11,0xffeae9ee,true);
            p.setTextAlign(Paint.Align.RIGHT);
            text(canvas,"••••  "+badge.uid.substring(badge.uid.length()-4),225,339,9,0xffb6b5c1,false);
            p.setTextAlign(Paint.Align.LEFT);
        }
        canvas.restore();
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(active?2.3f:1.35f);p.setColor(active?0xffd4a9ff:0xffa07ace);
        canvas.drawRoundRect(rect,25,25,p);
        p.setStyle(Paint.Style.FILL);canvas.restore();
    }
}
