package ir.moben.qolam;
import android.accessibilityservice.*; import android.graphics.*; import android.view.WindowManager;
import android.view.accessibility.*;

public class Hands extends AccessibilityService {
  static Hands me;
  protected void onServiceConnected() { me = this; }
  public void onDestroy() { me = null; super.onDestroy(); }
  public void onAccessibilityEvent(AccessibilityEvent e) {
    String n = String.valueOf(e.getPackageName());
    if (GholamService.self != null && (n.contains("launcher") || n.equals("com.miui.home"))) GholamService.self.wentHome();
  }
  public void onInterrupt() {}
  void shoot() {
    Rect r = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
    float x = r.width()/2f, y = r.height()*0.87f;
    Rect found = find(getRootInActiveWindow());
    if (found != null) { x = found.centerX(); y = found.centerY(); }
    Path path = new Path(); path.moveTo(x, y);
    dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,80)).build(), null, null);
  }
  Rect find(AccessibilityNodeInfo n) {
    if (n == null) return null;
    String d = String.valueOf(n.getContentDescription()).toLowerCase();
    if (d.contains("shutter") || d.contains("take photo") || d.contains("take picture")) { Rect b = new Rect(); n.getBoundsInScreen(b); return b; }
    for (int i=0;i<n.getChildCount();i++) { Rect b = find(n.getChild(i)); if (b != null) return b; }
    return null;
  }
}
