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
    AccessibilityNodeInfo root = getRootInActiveWindow();
    if (root == null || !String.valueOf(root.getPackageName()).toLowerCase().contains("camera")) return;
    if (click(root)) return;
    Rect r = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
    Path path = new Path(); path.moveTo(r.width()/2f, r.height()*0.87f);
    dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,60)).build(), null, null);
  }
  boolean click(AccessibilityNodeInfo n) {
    if (n == null) return false;
    String d = String.valueOf(n.getContentDescription()).toLowerCase();
    if (n.isClickable() && (d.contains("shutter") || d.contains("take photo") || d.contains("take picture"))) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    for (int i=0;i<n.getChildCount();i++) if (click(n.getChild(i))) return true;
    return false;
  }
}
