package ir.moben.qolam;
import android.accessibilityservice.*; import android.graphics.*; import android.view.WindowManager;
import android.view.accessibility.*;

public class Hands extends AccessibilityService {
  static Hands me;
  protected void onServiceConnected() { me = this; }
  public void onDestroy() { Mouse.stop(); me = null; super.onDestroy(); }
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
  Rect screen() { return getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds(); }
  GestureDescription.StrokeDescription stroke(float x, float y, float x2, long at, long len) {
    Path p = new Path(); p.moveTo(x, y); if (x2 != x) p.lineTo(x2, y);
    return new GestureDescription.StrokeDescription(p, at, len);
  }
  void tap(float fx, float fy) { float x = screen().width()*fx;
    dispatchGesture(new GestureDescription.Builder().addStroke(stroke(x, screen().height()*fy, x, 0, 60)).build(), null, null); }
  void doubleTap(float fx) { float x = screen().width()*fx, y = screen().height()/2f;
    dispatchGesture(new GestureDescription.Builder().addStroke(stroke(x,y,x,0,50)).addStroke(stroke(x,y,x,130,50)).build(), null, null); }
  void swipe(float from, float to) { float w = screen().width();
    dispatchGesture(new GestureDescription.Builder().addStroke(stroke(w*from, screen().height()/2f, w*to, 0, 220)).build(), null, null); }
  boolean press(String... keys) { return press(getRootInActiveWindow(), keys); }
  boolean press(AccessibilityNodeInfo n, String[] keys) {
    if (n == null) return false;
    String d = (n.getContentDescription() + "|" + n.getText()).toLowerCase();
    for (String k : keys) if (d.startsWith(k) || d.contains("|" + k))
      for (AccessibilityNodeInfo c = n; c != null; c = c.getParent())
        if (c.isClickable()) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    for (int i=0;i<n.getChildCount();i++) if (press(n.getChild(i), keys)) return true;
    return false;
  }
  // if the click just misses a button, move it onto the nearest one
  int[] snap(int x, int y) {
    int[] best = {x, y, (int)(32 * getResources().getDisplayMetrics().density)};
    near(getRootInActiveWindow(), x, y, best);
    return best;
  }
  void near(AccessibilityNodeInfo n, int x, int y, int[] best) {
    if (n == null || best[2] == 0) return;
    if (n.isClickable()) {
      Rect r = new Rect(); n.getBoundsInScreen(r);
      if (r.contains(x, y) && r.width() < screen().width()/2) { best[0] = x; best[1] = y; best[2] = 0; return; }
      int gap = (int)Math.hypot(Math.max(0, Math.max(r.left - x, x - r.right)), Math.max(0, Math.max(r.top - y, y - r.bottom)));
      if (gap > 0 && gap < best[2]) { best[0] = r.centerX(); best[1] = r.centerY(); best[2] = gap; }
    }
    for (int i = 0; i < n.getChildCount(); i++) near(n.getChild(i), x, y, best);
  }
  void scroll(boolean down) {
    float x = screen().width()/2f, a = screen().height()*(down ? .75f : .3f), b = screen().height()*(down ? .3f : .75f);
    Path p = new Path(); p.moveTo(x, a); p.lineTo(x, b);
    dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, 250)).build(), null, null);
  }
  boolean openText(String name) { return openText(getRootInActiveWindow(), name); }
  boolean openText(AccessibilityNodeInfo n, String name) {
    if (n == null) return false;
    String t = GholamService.norm(String.valueOf(n.getText() != null ? n.getText() : n.getContentDescription()).split("\n")[0]);
    if (!n.isEditable() && (t.contains(name) || Names.like(t, name) > .75))
      for (AccessibilityNodeInfo c = n; c != null; c = c.getParent())
        if (c.isClickable()) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    for (int i = 0; i < n.getChildCount(); i++) if (openText(n.getChild(i), name)) return true;
    return false;
  }
  // hold the mic button, then slide up to lock recording
  void voice() {
    float x = screen().width()*.92f, y = screen().height()*.93f;
    Rect r = button(getRootInActiveWindow());
    if (r != null) { x = r.centerX(); y = r.centerY(); }
    Path hold = new Path(); hold.moveTo(x, y);
    Path up = new Path(); up.moveTo(x, y); up.lineTo(x, y - screen().height()*.25f);
    GestureDescription.StrokeDescription first = new GestureDescription.StrokeDescription(hold, 0, 700, true);
    dispatchGesture(new GestureDescription.Builder().addStroke(first).build(), new GestureResultCallback() {
      public void onCompleted(GestureDescription g) {
        dispatchGesture(new GestureDescription.Builder().addStroke(first.continueStroke(up, 0, 500, false)).build(), null, null);
      }
    }, null);
  }
  Rect button(AccessibilityNodeInfo n) {
    if (n == null) return null;
    String d = (n.getContentDescription() + " " + n.getViewIdResourceName()).toLowerCase();
    if (d.contains("voice message") || d.contains("record") || d.contains("ضبط")) { Rect r = new Rect(); n.getBoundsInScreen(r); return r; }
    for (int i = 0; i < n.getChildCount(); i++) { Rect r = button(n.getChild(i)); if (r != null) return r; }
    return null;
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
