package ir.moben.qolam;
import android.accessibilityservice.GestureDescription; import android.content.Context; import android.graphics.*;
import android.view.*; import android.webkit.*; import android.widget.Toast;

class Mouse {
  static Mouse on;
  final Hands hands; final WindowManager wm; WebView web; View dot; WindowManager.LayoutParams at; int color = 0xFF007AFF, size;
  Mouse(Hands h) {
    hands = h; wm = h.getSystemService(WindowManager.class);
    size = (int)(32 * h.getResources().getDisplayMetrics().density);
    web = new WebView(h); Magic.setup(web);
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface public void ev(String type, float x, float y) { web.post(() -> event(type, x, y)); }
    }, "H");
    wm.addView(web, params(2, 2));
    dot = new View(h) {
      Paint p = new Paint(1);
      protected void onDraw(Canvas c) {
        float u = getWidth()/24f;
        if (color != 0xFF007AFF) { p.setStyle(Paint.Style.FILL); p.setColor(color & 0x66FFFFFF); c.drawCircle(2*u, 2*u, 7*u, p); }
        Path a = new Path(); a.moveTo(2*u,2*u); a.lineTo(2*u,19*u); a.lineTo(6.5f*u,15*u); a.lineTo(9.5f*u,22*u); a.lineTo(13*u,20.5f*u); a.lineTo(10*u,14*u); a.lineTo(16*u,14*u); a.close();
        p.setStyle(Paint.Style.FILL); p.setColor(-1); c.drawPath(a, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f*u); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xFF000000); c.drawPath(a, p);
      }
    };
    at = params(size, size); wm.addView(dot, at);
    web.loadUrl("https://app.local/mouse.html");
  }
  WindowManager.LayoutParams params(int w, int h) {
    WindowManager.LayoutParams l = new WindowManager.LayoutParams(w, h, 2032, 8|16|256|512, -3);
    l.gravity = Gravity.TOP | Gravity.LEFT; l.layoutInDisplayCutoutMode = 3; l.setFitInsetsTypes(0); return l;
  }
  float fromX, fromY;
  void event(String type, float x, float y) {
    if (on != this) return;
    Rect r = wm.getMaximumWindowMetrics().getBounds();
    float px = Math.min(r.width()-2, x*r.width()), py = Math.min(r.height()-2, y*r.height());
    if (type.equals("ready")) Toast.makeText(hands, "موس آماده‌ست: ☝️ حرکت، ✊ کلیک، 🖐 نگه داشتن، ✌️ اسکرول", 1).show();
    else if (type.startsWith("error")) Toast.makeText(hands, type, 1).show();
    else if (type.equals("move")) { color = 0xFF007AFF; place(px, py); }
    else if (type.equals("from")) { fromX = px; fromY = py; }
    else if (type.equals("drag")) { place(px, py); press(fromX, fromY, px, py, 250); }
    else if (type.equals("click")) { color = 0xFF34C759; place(px, py); int[] q = hands.snap((int)px, (int)py); press(q[0], q[1], q[0], q[1], 60); }
    else if (type.equals("hold")) { color = 0xFFFF9500; place(px, py); press(px, py, px, py, 800); }
    else if (type.equals("scroll")) { float m = r.height()/2f; press(r.width()/2f, m, r.width()/2f, m + y*r.height()*0.3f, 220); }
  }
  void place(float x, float y) { at.x = (int)x - size/12; at.y = (int)y - size/12; wm.updateViewLayout(dot, at); dot.invalidate(); }
  void press(float x, float y, float x2, float y2, long ms) {
    Path p = new Path(); p.moveTo(x, y); if (x != x2 || y != y2) p.lineTo(x2, y2);
    hands.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null);
  }
  static void start(Hands h) { if (on == null) on = new Mouse(h); }
  static void stop() {
    if (on == null) return;
    on.wm.removeView(on.dot); on.wm.removeView(on.web); on.web.destroy(); on = null;
  }
}
