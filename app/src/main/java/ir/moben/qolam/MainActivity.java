package ir.moben.qolam;
import android.app.*; import android.content.*; import android.content.pm.ResolveInfo;
import android.graphics.drawable.GradientDrawable; import android.media.MediaRecorder;
import android.net.Uri; import android.os.Bundle; import android.provider.Settings;
import android.widget.*; import java.io.File; import java.util.*;

public class MainActivity extends Activity {
  LinearLayout box; MediaRecorder rec; EditText phrase;
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    box = new LinearLayout(this); box.setOrientation(1); box.setPadding(50,120,50,50);
    ScrollView s = new ScrollView(this); s.setBackgroundColor(0xFF000000); s.addView(box); setContentView(s);
    TextView t = new TextView(this); t.setText("غلام"); t.setTextSize(40); t.setTextColor(-1); t.setGravity(17); box.addView(t);
    button("۱. اجازه‌ی میکروفون", v -> requestPermissions(new String[]{"android.permission.RECORD_AUDIO","android.permission.POST_NOTIFICATIONS"},1));
    button("۲. اجازه‌ی نمایش روی برنامه‌ها", v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName()))));
    button("ضبط صدای «جانم در خدمتم»", v -> record((Button)v, "hello"));
    phrase = new EditText(this); phrase.setHint("متن دستور، مثلاً: اینستا رو باز کن"); phrase.setTextColor(-1); phrase.setHintTextColor(0xFF888888); box.addView(phrase);
    button("ضبط جواب برای این دستور", v -> { String p = text(); if (p != null) record((Button)v, key(p)); });
    button("انتخاب برنامه برای این دستور", v -> pickApp());
    button("▶ روشن کردن غلام", v -> {
      if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0 || !Settings.canDrawOverlays(this)) toast("اول مرحله ۱ و ۲ را انجام بده");
      else { startForegroundService(new Intent(this, GholamService.class)); toast("چند ثانیه صبر کن، بعد بگو: غلام"); }
    });
    button("■ خاموش کردن", v -> stopService(new Intent(this, GholamService.class)));
  }
  static String norm(String s) { return s.replace('ي','ی').replace('ك','ک').replace("\u200c"," ").trim(); }
  static String key(String p) { return "r" + norm(p).hashCode(); }
  String text() { String p = norm(phrase.getText().toString()); if (p.isEmpty()) { toast("اول متن دستور را بنویس"); return null; } return p; }
  void toast(String m) { Toast.makeText(this, m, 1).show(); }
  void button(String label, android.view.View.OnClickListener l) {
    Button x = new Button(this); x.setText(label); x.setTextColor(-1);
    GradientDrawable g = new GradientDrawable(); g.setColor(0x22FFFFFF); g.setCornerRadius(50); g.setStroke(2,0x55FFFFFF); x.setBackground(g);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.topMargin = 30; box.addView(x,p); x.setOnClickListener(l);
  }
  void record(Button b, String name) {
    try {
      if (rec != null) { rec.stop(); rec.release(); rec = null; toast("ذخیره شد"); b.setText("ضبط دوباره"); return; }
      stopService(new Intent(this, GholamService.class));
      rec = new MediaRecorder(); rec.setAudioSource(1); rec.setOutputFormat(2); rec.setAudioEncoder(3);
      rec.setAudioSamplingRate(44100); rec.setAudioEncodingBitRate(128000);
      rec.setOutputFile(new File(getFilesDir(), name+".m4a").getPath()); rec.prepare(); rec.start();
      b.setText("● در حال ضبط... برای پایان بزن");
    } catch (Exception e) { rec = null; toast("ضبط نشد؛ اجازه‌ی میکروفون را بده"); }
  }
  void pickApp() {
    String p = text(); if (p == null) return;
    List<ResolveInfo> l = getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
    String[] names = new String[l.size()];
    for (int i=0;i<names.length;i++) names[i] = l.get(i).loadLabel(getPackageManager()).toString();
    new AlertDialog.Builder(this).setItems(names, (d,i) -> {
      getSharedPreferences("cmd",0).edit().putString(p, l.get(i).activityInfo.packageName).apply(); toast("دستور ذخیره شد");
    }).show();
  }
}
