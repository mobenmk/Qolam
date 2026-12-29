package ir.moben.qolam;
import android.app.Activity; import android.content.Intent; import android.graphics.drawable.GradientDrawable;
import android.net.Uri; import android.os.*; import android.provider.Settings;
import android.view.View; import android.widget.*;

public class MainActivity extends Activity {
  LinearLayout box; TextView status; Button power;
  int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density); }
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setStatusBarColor(0xFFF2F2F7); getWindow().setNavigationBarColor(0xFFF2F2F7);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(dp(24),dp(40),dp(24),dp(24));
    ScrollView s = new ScrollView(this); s.setBackgroundColor(0xFFF2F2F7); s.addView(box); setContentView(s);
    Robot r = new Robot(this); r.open = 1; box.addView(r, new LinearLayout.LayoutParams(-1,dp(130)));
    text("غلام", 34, 0xFF000000);
    status = text("", 16, 0xFF6E6E73);
    status.setBackground(round(0xFFFFFFFF)); status.setPadding(dp(16),dp(22),dp(16),dp(22));
    power = button("", 0xFF007AFF, -1, v -> {
      if (GholamService.running) stopService(new Intent(this, GholamService.class)); else start();
      v.postDelayed(this::refresh, 300);
    });
    button("دسترسی‌ها", -1, 0xFF007AFF, v -> permissions());
    if (Build.MANUFACTURER.equalsIgnoreCase("Xiaomi"))
      button("تنظیم شیائومی: پنجره در پس‌زمینه", -1, 0xFF007AFF, v -> {
        try { startActivity(new Intent("miui.intent.action.APP_PERM_EDITOR").setPackage("com.miui.securitycenter").putExtra("extra_pkgname", getPackageName())); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me())); }
      });
  }
  protected void onResume() {
    super.onResume(); GholamService.ui = this::refresh;
    if (!GholamService.running && ready()) start();
    refresh();
  }
  protected void onPause() { GholamService.ui = null; super.onPause(); }
  Uri me() { return Uri.parse("package:"+getPackageName()); }
  boolean ready() { return checkSelfPermission("android.permission.RECORD_AUDIO") == 0 && Settings.canDrawOverlays(this); }
  void start() {
    if (!ready()) { permissions(); return; }
    startForegroundService(new Intent(this, GholamService.class));
  }
  void permissions() {
    if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0)
      requestPermissions(new String[]{"android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"},1);
    else if (!Settings.canDrawOverlays(this)) startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me()));
    else if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
      startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me()));
    else Toast.makeText(this,"همه‌ی دسترسی‌ها داده شده",0).show();
  }
  public void onRequestPermissionsResult(int c, String[] p, int[] g) { if (checkSelfPermission("android.permission.RECORD_AUDIO") == 0) permissions(); }
  void refresh() {
    status.setText(GholamService.status);
    power.setText(GholamService.running ? "خاموش کردن" : "روشن کردن");
  }
  GradientDrawable round(int c) { GradientDrawable g = new GradientDrawable(); g.setColor(c); g.setCornerRadius(dp(16)); return g; }
  TextView text(String t, int size, int color) {
    TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color); v.setGravity(17); add(v); return v;
  }
  Button button(String t, int bg, int fg, View.OnClickListener l) {
    Button x = new Button(this); x.setText(t); x.setTextSize(17); x.setTextColor(fg); x.setBackground(round(bg));
    x.setStateListAnimator(null); x.setMinHeight(dp(54)); x.setOnClickListener(l); add(x); return x;
  }
  void add(View v) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.topMargin = dp(12); box.addView(v,p); }
}
