package ir.moben.qolam;
import android.animation.ValueAnimator; import android.content.Context; import android.graphics.*;
import android.view.*; import android.view.animation.OvershootInterpolator;

public class Robot extends View {
  WindowManager wm; boolean added, talking; int mood; float open; ValueAnimator anim;
  Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  Robot(Context c) { super(c); }
  float dp(float v) { return v * getResources().getDisplayMetrics().density; }
  void show() {
    if (!added) {
      wm = getContext().getSystemService(WindowManager.class);
      WindowManager.LayoutParams l = new WindowManager.LayoutParams((int)dp(72), (int)dp(84), 2038, 8|16|256|512, -3);
      l.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL; l.layoutInDisplayCutoutMode = 3; l.setFitInsetsTypes(0);
      DisplayCutout cut = wm.getCurrentWindowMetrics().getWindowInsets().getDisplayCutout();
      if (cut != null && !cut.getBoundingRectTop().isEmpty())
        l.x = cut.getBoundingRectTop().centerX() - wm.getCurrentWindowMetrics().getBounds().width()/2;
      wm.addView(this, l); added = true;
    }
    animateTo(1);
  }
  void hide() { if (added) animateTo(0); }
  void animateTo(float to) {
    if (anim != null) anim.cancel();
    anim = ValueAnimator.ofFloat(open, to); anim.setDuration(420);
    if (to > 0) anim.setInterpolator(new OvershootInterpolator(1.6f));
    anim.addUpdateListener(a -> { open = (float)a.getAnimatedValue(); if (to == 0 && open < 0.01f) remove(); invalidate(); });
    anim.start();
  }
  void remove() { if (added) { wm.removeView(this); added = false; open = 0; } }
  protected void onDraw(Canvas c) {
    float cx = getWidth()/2f, o = Math.max(0,open), u = dp(1);
    long t = System.currentTimeMillis();
    float w = (28 + 28*o)*u, top = 2*u, bottom = top + (28 + 40*o)*u;
    p.setColor(0xFF000000); c.drawRoundRect(cx-w/2, top, cx+w/2, bottom, 24*u, 24*u, p);
    if (o > 0.6f) {
      float eye = t % 3200 < 140 ? 1 : 6, y = bottom - 24*u; cx += (float)Math.sin(t/900.0)*3*u;
      int color = mood == 1 ? 0xFF5CFF9D : mood == 2 ? 0xFFFF3B30 : 0xFF40E0FF;
      if (mood == 2) cx += u * (float)Math.sin(t/25.0) * 2;
      p.setColor(color);
      if (mood == 1) eye = 3;
      if (mood == 2) { p.setStrokeWidth(3*u); c.drawLine(cx-17*u, y-13*u, cx-6*u, y-8*u, p); c.drawLine(cx+17*u, y-13*u, cx+6*u, y-8*u, p); }
      c.drawRoundRect(cx-15*u, y-eye*u, cx-7*u, y+eye*u, 4*u, 4*u, p);
      c.drawRoundRect(cx+7*u, y-eye*u, cx+15*u, y+eye*u, 4*u, 4*u, p);
      float m = talking ? (2 + 3*(float)Math.abs(Math.sin(t/90.0)))*u : 1.5f*u;
      c.drawRoundRect(cx-6*u, bottom-11*u-m, cx+6*u, bottom-11*u+m, m, m, p);
      p.setColor(0x66FF5C8A); c.drawCircle(cx-20*u, y+10*u, 3*u, p); c.drawCircle(cx+20*u, y+10*u, 3*u, p);
    }
    postInvalidateDelayed(32);
  }
}
