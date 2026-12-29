package ir.moben.qolam;
import android.animation.ValueAnimator; import android.content.Context; import android.graphics.*;
import android.view.*; import android.view.animation.*;

public class Island extends View {
  WindowManager wm; boolean added; float open; String text = ""; ValueAnimator anim;
  Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  Island(Context c) { super(c); wm = c.getSystemService(WindowManager.class); }
  float dp(float v) { return v * getResources().getDisplayMetrics().density; }
  void show(String t) {
    text = t.length() > 30 ? t.substring(0,30)+"…" : t;
    if (!added) {
      WindowManager.LayoutParams l = new WindowManager.LayoutParams(-1, (int)dp(190), 2038, 8|16|256|512, -3);
      l.gravity = Gravity.TOP; l.layoutInDisplayCutoutMode = 3; l.setFitInsetsTypes(0);
      wm.addView(this, l); added = true; animateTo(1);
    } else if (open < 1) animateTo(1);
    invalidate();
  }
  void animateTo(float to) {
    if (anim != null) anim.cancel();
    anim = ValueAnimator.ofFloat(open, to); anim.setDuration(550);
    anim.setInterpolator(to > 0 ? new OvershootInterpolator(1.4f) : new AccelerateInterpolator());
    anim.addUpdateListener(a -> { open = (float)a.getAnimatedValue(); if (to == 0 && open <= 0.01f) remove(); invalidate(); });
    anim.start();
  }
  void hide() { if (added) animateTo(0); }
  void remove() { if (added) { wm.removeView(this); added = false; open = 0; } }
  protected void onDraw(Canvas c) {
    float cx = getWidth()/2f, o = Math.max(0,open), time = System.currentTimeMillis()%3000/3000f;
    float w = dp(28) + o*(getWidth()-dp(60)), hh = dp(28) + o*dp(130), top = dp(5);
    RectF r = new RectF(cx-w/2, top, cx+w/2, top+hh);
    Matrix m = new Matrix(); m.setRotate(time*360, cx, top+hh/2);
    SweepGradient g = new SweepGradient(cx, top+hh/2, new int[]{0xFF00E5FF,0xFF7C4DFF,0xFFFF2D95,0xFFFFB300,0xFF00E5FF}, null); g.setLocalMatrix(m);
    p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(0xF2000000); c.drawRoundRect(r, dp(40), dp(40), p);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setShader(g); c.drawRoundRect(r, dp(40), dp(40), p);
    p.setStyle(Paint.Style.FILL);
    if (o > 0.7f) {
      for (int i=-7;i<=7;i++) {
        float a = dp(5) + dp(22)*(float)Math.abs(Math.sin(time*6.283*3+i*0.7))*(1-Math.abs(i)/9f);
        c.drawRoundRect(cx+i*dp(11)-dp(3), top+dp(70)-a, cx+i*dp(11)+dp(3), top+dp(70)+a, dp(3), dp(3), p);
      }
      p.setShader(null); p.setColor(-1); p.setTextSize(dp(19)); p.setTextAlign(Paint.Align.CENTER);
      c.drawText(text, cx, top+dp(128), p);
    }
    postInvalidateOnAnimation();
  }
}
