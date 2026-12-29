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
  AccessibilityNodeInfo box() {
    AccessibilityNodeInfo n = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
    return n != null && n.isEditable() ? n : null;
  }
  String text(AccessibilityNodeInfo n) { return n.isShowingHintText() || n.getText() == null ? "" : n.getText().toString(); }
  boolean set(AccessibilityNodeInfo n, String t) {
    android.os.Bundle b = new android.os.Bundle();
    b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t);
    return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
  }
  boolean type(String t) { AccessibilityNodeInfo n = box(); return n != null && set(n, (text(n) + " " + t).trim()); }
  void erase(int count) {
    AccessibilityNodeInfo n = box(); if (n == null) return;
    String t = text(n).trim();
    for (int i = 0; i < count && !t.isEmpty(); i++) t = t.substring(0, Math.max(0, t.lastIndexOf(' '))).trim();
    set(n, t);
  }
  boolean send() { return tapSend(getRootInActiveWindow()); }
  boolean tapSend(AccessibilityNodeInfo n) {
    if (n == null) return false;
    String d = (n.getContentDescription() + " " + n.getViewIdResourceName()).toLowerCase();
    if (!n.isEditable() && (d.contains("send") || d.contains("ارسال")))
      for (AccessibilityNodeInfo c = n; c != null; c = c.getParent())
        if (c.isClickable()) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    for (int i=0;i<n.getChildCount();i++) if (tapSend(n.getChild(i))) return true;
    return false;
  }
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
