package ir.moben.qolam;
import android.app.*; import android.content.Intent; import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer; import android.net.Uri; import android.telecom.*; import android.database.Cursor; import android.provider.ContactsContract.CommonDataKinds.Phone; import android.hardware.camera2.CameraManager; import android.os.*; import android.provider.MediaStore;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*; import org.vosk.android.RecognitionListener;

public class GholamService extends Service implements RecognitionListener {
  static boolean running; static String status = "خاموش"; static Runnable ui;
  Model model; SpeechService speech; Robot robot; boolean awake, busy, dead, camOpen, typing; String raw = ""; static GholamService self; PowerManager.WakeLock lock;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; typing = false; if (!camOpen) robot.hide(); };
  public IBinder onBind(Intent i) { return null; }
  public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  void say(String s) { status = s; if (ui != null) ui.run(); }
  public void onCreate() {
    super.onCreate(); running = true; self = this; say("دارم آماده می‌شم...");
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("g","غلام",2));
    startForeground(1, new Notification.Builder(this,"g").setSmallIcon(R.drawable.icon).setContentTitle("غلام آماده‌ست").build());
    lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qolam:l"); lock.acquire();
    robot = new Robot(this);
    registerReceiver(battery, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    StorageService.unpack(this, "model-fa", "model", m -> {
      if (dead) return;
      try { model = m; speech = new SpeechService(new Recognizer(m,16000f),16000f); speech.startListening(this); say("آماده‌ام، بگو: غلام"); }
      catch (Exception e) { onError(e); }
    }, this::onError);
  }
  static String norm(String s) { return s.replace('ي','ی').replace('ك','ک').replace('آ','ا').replace("\u200c"," ").trim(); }
  static boolean has(String s, String... words) { for (String w : words) { if (s.contains(w)) return true;
      if (w.length() > 3 && !w.contains(" ")) for (String t : s.split(" ")) if (t.length() > 3 && Names.lev(t,w) <= 1) return true; }
    return false; }
  String last = ""; Runnable pending;
  void heard(String json, String field) {
    if (busy) return;
    String s;
    try { raw = new JSONObject(json).optString(field).trim(); s = norm(raw); } catch (Exception e) { return; }
    boolean end = field.equals("text");
    if (s.isEmpty() || (!end && s.equals(last))) return;
    last = s; h.removeCallbacks(pending);
    if (typing) { if (end) { dictate(s); last = ""; } else stay(); return; }
    if (end) { process(s); last = ""; return; }
    if (awake || named(s)) {
      robot.show();
      pending = () -> { if (!busy && process(s)) speech.reset(); last = ""; };
      h.postDelayed(pending, 450);
    }
  }
  boolean named(String s) { return s.matches(".*(غلام|قلام|غلم|غلوم|قلوم|گلام|غولام|علام|کلام).*"); }
  boolean process(String s) {
    say("شنیدم: " + s);
    boolean name = named(s);
    if (!awake && !name) return false;
    if (command(s, awake || name)) return true;
    if (name) { awake = true; robot.show(); stay(); boolean only = s.split(" ").length < 3;
      robot.mood = only ? 1 : 2; play(only ? "hello" : "what", () -> {}); return true; }
    return false;
  }
  void stay() { h.removeCallbacks(sleep); h.postDelayed(sleep, 30000); }
  boolean command(String s, boolean called) {
    if (called && s.contains("بنویس")) {
      typing = true; awake = true; robot.show(); stay();
      type(raw.substring(raw.indexOf("بنویس") + 5)); return true;
    }
    if (called && s.contains("بفرست")) { send(); finish("ok", null); return true; }
    if (called && !viewing && s.contains("پاک کن")) { erase(s); finish("ok", null); return true; }
    if (has(s,"اخرین","اخری") && has(s,"عکس","ویدیو","فیلم")) { latest(!s.contains("عکس")); finish("ok", null); return true; }
    if (viewing && Hands.me != null) {
      int back = android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK;
      if (has(s,"بعدی")) Hands.me.swipe(0.85f, 0.15f);
      else if (has(s,"قبلی")) Hands.me.swipe(0.15f, 0.85f);
      else if (has(s,"زوم","زود کن")) Hands.me.doubleTap(has(s,"چپ") ? 0.25f : has(s,"راست") ? 0.75f : 0.5f);
      else if (has(s,"پلی","پخش")) { if (!Hands.me.press("play","پخش")) Hands.me.tap(0.5f, 0.5f); }
      else if (has(s,"تایید","تائید")) Hands.me.press("delete","move to","ok","حذف");
      else if (has(s,"پاک کن","حذف")) Hands.me.press("delete","trash","حذف");
      else if (has(s,"گالری") && has(s,"ببند")) { viewing = false; Hands.me.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME); }
      else if (has(s,"بیرون","ببند")) Hands.me.performGlobalAction(back);
      else return appOrCamera(s);
      finish("ok", null); return true;
    }
    return appOrCamera(s);
  }
  boolean appOrCamera(String s) {
    boolean called = true;
    boolean cam = has(s,"دوربین","دور بین","دربین","دوبین","کمره","کامره");
    if (called && has(s,"بخواب","بخاب","خاموش شو","خاموش شه")) { camOpen = false; finish("bye", this::stopSelf); return true; }
    if (has(s,"ببند","بسته","بند کن")) {
      camOpen = false;
      if (Hands.me != null) Hands.me.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
      finish("ok", null); return true;
    }
    if (has(s,"عکس","اکس") && has(s,"بگیر","بگی","بنداز")) {
      int wait = camOpen ? 200 : 2500;
      if (!camOpen) openCamera();
      finish("ok", null);
      h.postDelayed(() -> { if (Hands.me != null) Hands.me.shoot(); else say("برای عکس، دسترس‌پذیری غلام را خاموش و دوباره روشن کن"); }, wait);
      return true;
    }
    if (has(s,"زنگ") || (s.contains("تماس") && has(s,"بگیر","بزن"))) { call(s); return true; }
    if (s.contains("تماس") && has(s,"باز")) { go(new Intent(Intent.ACTION_DIAL)); finish("ok", null); return true; }
    if (s.contains("چراغ")) {
      try { CameraManager c = getSystemService(CameraManager.class); c.setTorchMode(c.getCameraIdList()[0], !has(s,"خاموش","بند","گل")); } catch (Exception e) { onError(e); }
      finish("ok", null); return true;
    }
    if (cam) { openCamera(); finish("ok", null); return true; }
    if (s.matches(".*(باز|واز) ?(کن|کو).*")) { openApp(s); return true; }
    return false;
  }
  void go(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { onError(e); } }
  void call(String s) {
    int sim = -1;
    String line = "(سیم ?کارت|سیم|خط) ?";
    if (s.matches(".*" + line + "(دوم|دو|2|۲).*")) sim = 1;
    else if (s.matches(".*" + line + "(اول|یک|یه|1|۱).*")) sim = 0;
    s = s.replaceAll("(از |با )?" + line + "(دوم|دو|اول|یک|یه|1|2|۱|۲)", " ");
    StringBuilder q = new StringBuilder(); boolean skipped = false;
    for (String w : s.split(" "))
      if (!skipped && named(w)) skipped = true;
      else if (!w.isEmpty() && !w.matches("زنگ|بزن|بزنی|بزنید|به|تماس|بگیر|با|رو|را|برای|برا|یک|یه")) q.append(w).append(' ');
    String want = q.toString().trim();
    if (want.isEmpty()) { say("به کی زنگ بزنم؟"); finish("who", null); return; }
    String number = null, found = ""; int best = 0, count = 0;
    try (Cursor c = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
      while (c != null && c.moveToNext()) {
        String n = c.getString(0); if (n == null) continue;
        int sc = Names.score(want, norm(n));
        if (sc > best) { best = sc; number = c.getString(1); found = n; count = 1; }
        else if (sc == best && sc > 0 && !n.equals(found)) count++;
      }
    } catch (Exception e) { onError(e); }
    if (number == null) { say("مخاطب پیدا نشد: " + want); finish("no", null); return; }
    say("تماس با " + found);
    boolean sure = best >= 2 && count == 1;
    Intent i = new Intent(sure ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.fromParts("tel", number, null));
    int card = sim;
    finish(sure ? "call" : "check", () -> { if (sure && card >= 0) callWith(i.getData(), card); else go(i); stay(); });
  }
  void callWith(Uri number, int card) {
    try {
      TelecomManager t = getSystemService(TelecomManager.class);
      java.util.List<PhoneAccountHandle> sims = t.getCallCapablePhoneAccounts();
      Bundle b = new Bundle();
      if (card < sims.size()) b.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sims.get(card));
      t.placeCall(number, b);
    } catch (SecurityException e) { onError(e); }
  }
  void dictate(String s) {
    say("تایپ: " + raw); stay();
    int words = s.split(" ").length;
    if (words <= 3 && has(s,"وایسا","وایستا","صبر کن","تمام")) { typing = false; finish("ok", null); return; }
    if (words <= 6 && s.contains("پاک کن")) { erase(s); return; }
    String t = raw.replaceFirst("^(غلام )?(بنویس)? ?", "");
    if (s.endsWith("بفرست")) {
      type(t.substring(0, Math.max(0, t.lastIndexOf("بفرست"))));
      typing = false; h.postDelayed(() -> { send(); finish("ok", null); }, 400); return;
    }
    type(t);
  }
  boolean ready() { if (Hands.me != null) return true; say("دسترس‌پذیری غلام را خاموش و روشن کن"); return false; }
  void type(String t) { if (!t.trim().isEmpty() && ready() && !Hands.me.type(t.trim())) say("اول روی کادر نوشتن بزن"); }
  void send() { if (ready() && !Hands.me.send()) say("دکمه‌ی ارسال پیدا نشد"); }
  void erase(String s) {
    String[] nums = {"یک","دو","سه","چهار","پنج","شش","هفت","هشت","نه","ده"};
    int n = 1;
    for (String w : s.split(" ")) for (int i = 0; i < nums.length; i++) if (w.equals(nums[i]) || w.equals("" + (i+1))) n = i+1;
    if (w6(s)) n = 6;
    if (ready()) Hands.me.erase(s.contains("همه") ? 100000 : n);
  }
  boolean w6(String s) { return s.contains("شیش"); }
  void openApp(String s) {
    StringBuilder b = new StringBuilder();
    for (String w : s.split(" "))
      if (!named(w) && !w.matches("باز|واز|کن|کو|کنی|رو|را|برنامه|اپ|لطفا|یه")) b.append(w).append(' ');
    String q = b.toString().trim();
    String[] map = {"ایمو","imo","واتساپ","whatsapp","واتس اپ","whatsapp","تلگرام","telegram","اینستا","instagram","اینستاگرام","instagram","یوتیوب","youtube","کروم","chrome","گالری","gallery","تنظیمات","settings","فیسبوک","facebook","تیک تاک","musically","ترموکس","termux","پلی استور","vending","ماشین حساب","calculator","ساعت","clock","موزیک","music","گیت هاب","github","روبیکا","rubika","ایتا","eitaa","نقشه","maps","پیام","messag","دوربین","camera","فایل","file","مخاطبین","contacts","تماس","dialer","مارکت","market","بازار","bazaar","مایکت","myket","اسنپ","snapp","دیوار","divar","بله","bale","سروش","splus","شاد","shad","وی پی ان","vpn","جیمیل","gm","گوگل","google","تقویم","calendar","ضبط","record"};
    String token = null;
    for (int i = 0; i < map.length; i += 2) if (q.equals(map[i])) token = map[i+1];
    android.content.pm.PackageManager pm = getPackageManager();
    String pick = null; double best = 0;
    for (android.content.pm.ResolveInfo a : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
      String label = norm(a.loadLabel(pm).toString()).toLowerCase(), pkg = a.activityInfo.packageName.toLowerCase();
      double like = 0; String bq = Names.bones(q);
      for (String part : (label + " " + label.replace(" ","") + " " + pkg.substring(pkg.lastIndexOf('.')+1)).split(" "))
        like = Math.max(like, Math.max(Names.like(q, part), bq.length() < 2 ? 0 : Names.like(bq, Names.bones(part))));
      double sc = q.isEmpty() ? 0 : label.equals(q) ? 9 : token != null && label.equals(token) ? 8
        : token != null && (label.contains(token) || pkg.contains(token)) ? 6 : q.length() > 2 && label.contains(q) ? 5 : like;
      if (sc > best) { best = sc; pick = a.activityInfo.packageName; }
    }
    if (pick == null || best < 0.6) { say("برنامه پیدا نشد: " + q); finish("noapp", null); return; }
    viewing = token != null && token.equals("gallery"); camOpen = false; go(pm.getLaunchIntentForPackage(pick)); finish("ok", null);
  }
  boolean viewing;
  void latest(boolean video) {
    Uri base = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
    try (Cursor c = getContentResolver().query(base, new String[]{"_id"}, null, null, "date_added DESC")) {
      if (c != null && c.moveToFirst()) {
        go(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.withAppendedPath(base, c.getString(0)), video ? "video/*" : "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        viewing = true;
      }
    } catch (Exception e) { onError(e); }
  }
  boolean low, full, plugged;
  android.content.BroadcastReceiver battery = new android.content.BroadcastReceiver() {
    public void onReceive(android.content.Context c, Intent i) {
      int level = i.getIntExtra("level", 50) * 100 / Math.max(1, i.getIntExtra("scale", 100));
      boolean on = i.getIntExtra("plugged", 0) != 0;
      if (on && !plugged) announce(low ? "relief" : "plug", 1);
      plugged = on;
      if (!on && level <= 15 && !low) { low = true; announce("low", 2); }
      if (level > 20) low = false;
      if (on && level == 100 && !full) { full = true; announce("full", 1); }
      if (level < 95) full = false;
    }
  };
  void announce(String file, int mood) {
    if (busy || typing) return;
    robot.mood = mood; robot.show(); play(file, () -> h.postDelayed(sleep, 3000));
  }
  void openCamera() {
    camOpen = true;
    try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (Exception e) { camOpen = false; onError(e); }
  }
  void wentHome() { viewing = false; if (camOpen) { camOpen = false; robot.hide(); } }
  void finish(String file, Runnable then) {
    awake = true; robot.mood = file.startsWith("no") ? 2 : 1; robot.show(); stay();
    play(file, () -> { if (then != null) then.run(); });
  }
  void play(String file, Runnable then) {
    busy = true; robot.talking = true; if (speech != null) speech.setPause(true);
    boolean[] done = {false};
    Runnable resume = () -> { if (done[0]) return; done[0] = true; busy = false; robot.talking = false; if (speech != null) { speech.reset(); speech.setPause(false); } then.run(); };
    h.postDelayed(resume, 7000);
    try (AssetFileDescriptor a = getAssets().openFd(file + ".mp3")) {
      MediaPlayer p = new MediaPlayer(); p.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
      p.prepare(); p.setOnCompletionListener(x -> { x.release(); resume.run(); }); p.start();
    } catch (Exception e) { onError(e); h.post(resume); }
  }
  public void onPartialResult(String s) { heard(s,"partial"); }
  public void onResult(String s) { heard(s,"text"); }
  public void onFinalResult(String s) {}
  public void onTimeout() {}
  public void onError(Exception e) { say("خطا: " + e.getMessage()); }
  public void onDestroy() {
    dead = true; unregisterReceiver(battery); self = null; running = false; say("خاموش"); h.removeCallbacksAndMessages(null); robot.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
    if (lock.isHeld()) lock.release();
  }
}
