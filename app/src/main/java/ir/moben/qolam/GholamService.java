package ir.moben.qolam;
import android.app.*; import android.content.Intent; import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer; import android.net.Uri; import java.util.Calendar; import android.telecom.*; import android.database.Cursor; import android.provider.ContactsContract.CommonDataKinds.Phone; import android.hardware.camera2.CameraManager; import android.os.*; import android.provider.MediaStore;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*; import org.vosk.android.RecognitionListener;

public class GholamService extends Service implements RecognitionListener {
  static boolean running; static String status = "خاموش"; static Runnable ui;
  Model model; Ear speech; Robot robot; boolean awake, busy, dead, camOpen, typing; String raw = ""; static GholamService self; PowerManager.WakeLock lock;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; typing = false; recording = false; quiet(false); game = 0; if (!camOpen) robot.hide(); };
  public IBinder onBind(Intent i) { return null; }
  public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  void say(String s) { status = s; if (ui != null) ui.run(); }
  public void onCreate() {
    super.onCreate(); running = true; self = this; say("دارم آماده می‌شم...");
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("g","نوا",2));
    startForeground(1, new Notification.Builder(this,"g").setSmallIcon(R.drawable.icon).setContentTitle("نوا آماده‌ست").build());
    lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qolam:l"); lock.acquire();
    robot = new Robot(this); h.postDelayed(alive, 120000);
    registerReceiver(battery, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    StorageService.unpack(this, "model-fa", "model", m -> {
      if (dead) return;
      try { model = m; speech = new Ear(new Recognizer(m,16000f)); speech.startListening(this);
        StorageService.unpack(this, "model-en", "model2", m2 -> { try { speech.onEnglish = this::english; speech.en = new Recognizer(m2,16000f); } catch (Exception x) { onError(x); } }, this::onError);
        say("آماده‌ام، بگو: نوا"); }
      catch (Exception e) { onError(e); }
    }, this::onError);
  }
  static String norm(String s) { return s.replace('ي','ی').replace('ك','ک').replace('آ','ا').replace("\u200c"," ").trim(); }
  static boolean has(String s, String... words) { return c(s, words); }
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
      h.postDelayed(pending, 380);
    }
  }
  boolean named(String s) {
    for (String t : s.split(" ")) if (t.matches("نوا|نووا|نوبا|نوای|نووای|نواا")) return true;
    return false;
  }
  // English speech is turned into the Persian command words
  void english(String json) {
    if (busy) return;
    String e;
    try { e = new JSONObject(json).optString("text"); } catch (Exception x) { return; }
    boolean name = e.matches(".*\\b(nova|no va|nover)\\b.*");
    if (e.isEmpty() || (!awake && !name)) return;
    String[] map = {"nova","نوا","no va","نوا","nover","نوا","scroll down","برو پایین","go down","برو پایین","scroll up","برو بالا","go up","برو بالا",
      "what time is it","ساعت چنده","go back","برگرد","go home","صفحه اصلی","take a photo","عکس بگیر","take a picture","عکس بگیر","tell me a joke","جوک بگو",
      "open","باز کن","close","ببند","gallery","گالری","camera","دوربین","call","زنگ بزن","mouse","موس","module","ماژول","share","شیر","settings","تنظیمات","sleep","بخواب","the","","please",""};
    String t = " " + e + " ";
    for (int i = 0; i < map.length; i += 2) t = t.replace(" " + map[i] + " ", " " + map[i+1] + " ");
    t = norm(t.replaceAll(" +", " "));
    if (t.matches(".*[ء-ی].*") && process(t)) speech.reset();
  }
  boolean process(String s) {
    say("شنیدم: " + s);
    boolean name = named(s);
    if (!awake && !name) return false;
    if (command(s, awake || name)) return true;
    if (name) { awake = true; robot.show(); stay(); boolean only = s.split(" ").length < 3;
      robot.mood = only ? 1 : 2; play(only ? "hello" : "what", () -> {}); return true; }
    return false;
  }
  void stay() { quiet(true); h.removeCallbacks(sleep); h.postDelayed(sleep, 30000); }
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
    if (extra(s)) return true;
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
      h.postDelayed(() -> { if (Hands.me != null) Hands.me.shoot(); else say("برای عکس، دسترس‌پذیری نوا را خاموش و دوباره روشن کن"); }, wait);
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
    int card = sim;
    String key = "c:" + want, known = prefs().getString(key, null);
    if (known != null) { dial(known.split("\\|")[1], known.split("\\|")[0], card, true); return; }
    java.util.TreeMap<String,Object[]> all = new java.util.TreeMap<>();
    try (Cursor c = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
      while (c != null && c.moveToNext()) {
        String n = c.getString(0); if (n == null) continue;
        String m = norm(n);
        double sc = Names.score(want, m);
        if (sc == 0) sc = Math.max(Names.like(want, m), Names.like(Names.bones(want), Names.bones(m))) * 0.9;
        if (sc >= 0.45) all.put(n, new Object[]{sc, c.getString(1)});
      }
    } catch (Exception e) { onError(e); }
    if (all.isEmpty()) { say("مخاطب پیدا نشد: " + want); finish("no", null); return; }
    java.util.List<String> top = new java.util.ArrayList<>(all.keySet());
    top.sort((a, b) -> Double.compare((double)all.get(b)[0], (double)all.get(a)[0]));
    double best = (double)all.get(top.get(0))[0];
    if (best >= 2 && (top.size() == 1 || (double)all.get(top.get(1))[0] < best)) { dial((String)all.get(top.get(0))[1], top.get(0), card, true); return; }
    if (best < 0.6) { say("مخاطب پیدا نشد: " + want); finish("no", null); return; }
    go(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", (String)all.get(top.get(0))[1], null))); say(top.get(0)); finish("ok", null);
  }
  void dial(String number, String name, int card, boolean sure) {
    say("تماس با " + name);
    Intent i = new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null));
    finish("call", () -> { if (card >= 0) callWith(i.getData(), card); else go(i); stay(); });
  }
  android.content.SharedPreferences prefs() { return getSharedPreferences("learn", 0); }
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
    String t = raw.replaceFirst("^(نوا )?(بنویس)? ?", "");
    if (s.endsWith("بفرست")) {
      type(t.substring(0, Math.max(0, t.lastIndexOf("بفرست"))));
      typing = false; h.postDelayed(() -> { send(); finish("ok", null); }, 400); return;
    }
    type(t);
  }
  boolean ready() { if (Hands.me != null) return true; say("دسترس‌پذیری نوا را خاموش و روشن کن"); return false; }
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
    String known = prefs().getString("a:" + q, null);
    if (known != null && pm.getLaunchIntentForPackage(known) != null) { launch(known, token); return; }
    java.util.List<Object[]> all = new java.util.ArrayList<>();
    for (android.content.pm.ResolveInfo a : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
      String label = norm(a.loadLabel(pm).toString()).toLowerCase(), pkg = a.activityInfo.packageName.toLowerCase();
      double like = 0; String bq = Names.bones(q);
      for (String part : (label + " " + label.replace(" ","") + " " + pkg.substring(pkg.lastIndexOf('.')+1)).split(" "))
        like = Math.max(like, Math.max(Names.like(q, part), bq.length() < 2 ? 0 : Names.like(bq, Names.bones(part))));
      double sc = q.isEmpty() ? 0 : label.equals(q) ? 9 : token != null && label.equals(token) ? 8
        : token != null && (label.contains(token) || pkg.contains(token)) ? 6 : q.length() > 2 && label.contains(q) ? 5 : like;
      if (sc >= 0.35) all.add(new Object[]{sc, label, a.activityInfo.packageName});
    }
    all.sort((m, n) -> Double.compare((double)n[0], (double)m[0]));
    if (all.isEmpty()) { say("برنامه پیدا نشد: " + q); finish("noapp", null); return; }
    if ((double)all.get(0)[0] >= 5) { launch((String)all.get(0)[2], token); return; }
    if ((double)all.get(0)[0] < 0.55) { say("برنامه پیدا نشد: " + q); finish("noapp", null); return; }
    launch((String)all.get(0)[2], token);
  }
  void launch(String pkg, String token) {
    viewing = token != null && token.equals("gallery"); camOpen = false; go(getPackageManager().getLaunchIntentForPackage(pkg)); finish("ok", null);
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
  int game, secret, tries;
  Runnable alive = new Runnable() { public void run() {
    if (!awake && !busy && getSystemService(PowerManager.class).isInteractive()) {
      robot.mood = Math.random() < 0.5 ? 0 : 1; robot.show(); h.postDelayed(sleep, 3500); }
    h.postDelayed(this, 240000 + (int)(Math.random()*240000));
  } };
  // same-sounding letters count as equal, and long words may be one letter off
  static String key(String w) {
    return w.replaceAll("[وعء]","").replace('ق','غ').replace('ح','ه').replaceAll("[صث]","س").replaceAll("[ذضظ]","ز").replace('ط','ت');
  }
  static boolean c(String s, String... words) {
    for (String x : words) {
      if (s.contains(x)) return true;
      boolean all = true;
      for (String part : x.trim().split(" ")) {
        String k = key(part); boolean found = false;
        for (String t : s.split(" ")) { String q = key(t); if ((k.length() > 1 && q.equals(k)) || (k.length() > 4 && Names.lev(q,k) <= 1)) { found = true; break; } }
        if (!found) { all = false; break; }
      }
      if (all) return true;
    }
    return false;
  }
  void talk(String... files) { awake = true; robot.mood = 1; robot.show(); stay(); chain(files, 0); }
  void chain(String[] f, int i) { if (i < f.length) play(f[i], () -> chain(f, i+1)); }
  static int number(String s) {
    String[] w = {"یک","دو","سه","چهار","پنج","شش","هفت","هشت","نه","ده","یازده","دوازده","سیزده","چهارده","پانزده","شانزده","هفده","هجده","نوزده","بیست","سی","چهل","پنجاه"};
    int n = 0;
    for (String t : s.split(" ")) {
      if (t.matches("[0-9۰-۹]{1,3}")) return Integer.parseInt(t);
      if (t.equals("یه")) n += 1;
      if (t.equals("پونزده")) n += 15;
      for (int i = 0; i < w.length; i++) if (t.equals(w[i])) n += i < 20 ? i+1 : (i-17)*10;
    }
    return n;
  }
  boolean global(int action) { if (ready()) Hands.me.performGlobalAction(action); finish("ok", null); return true; }
  void media(int key) {
    android.media.AudioManager a = getSystemService(android.media.AudioManager.class);
    a.dispatchMediaKeyEvent(new android.view.KeyEvent(0, key)); a.dispatchMediaKeyEvent(new android.view.KeyEvent(1, key));
  }
  static boolean said(String s, String re) {
    String[] t = s.split(" ");
    for (int i = 0; i < t.length; i++) if (t[i].matches(re) || (i+1 < t.length && (t[i]+t[i+1]).matches(re))) return true;
    return false;
  }
  boolean recording, focused;
  // pause other music while listening to a command
  void quiet(boolean on) {
    if (on == focused) return; focused = on;
    android.media.AudioManager a = getSystemService(android.media.AudioManager.class);
    if (on) a.requestAudioFocus(null, 3, 2); else a.abandonAudioFocus(null);
  }
  void findChat(String name, int tries) {
    if (Hands.me.openText(name)) { finish("ok", null); return; }
    if (tries == 0) { say("پیدا نشد: " + name); finish("no", null); return; }
    Hands.me.scroll(true); h.postDelayed(() -> { if (Hands.me != null) findChat(name, tries-1); }, 700);
  }
  boolean extra(String s) {
    boolean leave = c(s,"بیرون","خارج","ببند","بسته");
    if (leave && (c(s,"دوربین") || (!viewing && c(s,"بیرون","خارج")))) {
      camOpen = false; Mouse.stop(); go(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); finish("ok", null); return true; }
    if (c(s,"منظومه","شمسی","سیاره")) { Mouse.stop(); go(new Intent(this, Magic.class).putExtra("p","nur.html#solar").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)); talk("nur"); return true; }
    if (recording) {
      if (c(s,"بفرست")) { recording = false; send(); stay(); }
      else if (c(s,"لغو","کنسل")) { recording = false; if (ready()) Hands.me.press("cancel","delete","لغو","حذف"); stay(); }
      return true;
    }
    if (c(s,"ویس بگیر","ویس بده","صدا ضبط کن")) { if (ready()) { recording = true; robot.show(); stay(); h.removeCallbacks(sleep); h.postDelayed(sleep, 120000); Hands.me.voice(); } return true; }
    if (c(s,"پیوی","پی وی","چت ")) {
      String name = s.replaceAll("نوا|پیوی|پی وی|چت|باز کن| رو | را |برو تو|تو ", " ").replaceAll(" +", " ").trim();
      if (!name.isEmpty() && ready()) { stay(); findChat(name, 6); return true; }
    }
    if (c(s,"برو پایین","بیا پایین","پایین برو","اسکرول پایین")) { if (ready()) Hands.me.scroll(true); stay(); return true; }
    if (c(s,"برو بالا","بیا بالا","بالا برو","اسکرول بالا")) { if (ready()) Hands.me.scroll(false); stay(); return true; }
    if (c(s,"راهنما","کمک")) { go(new Intent(this, Magic.class).putExtra("p","help.html").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)); finish("ok", null); return true; }
    if (said(s,"شیر|شایر|شییر|شیعر|شعر|شئر|شیرینگ|share") && !c(s,"ببند")) { Mouse.stop(); go(new Intent(this, Toss.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)); talk("toss"); return true; }
    if (c(s,"فراموش کن")) { prefs().edit().clear().apply(); talk("ok"); return true; }
    if (c(s,"سرچ کن","جستجو کن")) {
      String q = s.replaceAll("نوا|سرچ کن|جستجو کن|تو |توی |در |یوتیوب|گوگل| رو | را ", " ").trim();
      go(new Intent(Intent.ACTION_VIEW, Uri.parse((s.contains("یوتیوب") ? "https://youtube.com/results?search_query=" : "https://google.com/search?q=") + Uri.encode(q))));
      talk("search"); return true; }
    if (c(s,"بیدارم کن","الارم") && number(s) > 0) {
      go(new Intent("android.intent.action.SET_ALARM").putExtra("android.intent.extra.alarm.HOUR", number(s.replace("نیم","")) % 24).putExtra("android.intent.extra.alarm.MINUTES", s.contains("نیم") ? 30 : 0).putExtra("android.intent.extra.alarm.SKIP_UI", true));
      talk("ok"); return true; }
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(.*) (بعلاوه|به اضافه|منهای|ضربدر|ضرب در|تقسیم بر) (.*)").matcher(s);
    if (m.matches()) {
      int a = number(m.group(1)), b = number(m.group(3)); String o = m.group(2);
      int r = o.startsWith("ض") ? a*b : o.startsWith("تق") ? (b == 0 ? 0 : a/b) : o.equals("منهای") ? a-b : a+b;
      say("جواب: " + r); if (r >= 0 && r <= 100) talk("n" + r); else android.widget.Toast.makeText(this, "جواب: " + r, 1).show();
      return true; }
    if (c(s,"یادداشت کن")) {
      prefs().edit().putString("note", prefs().getString("note","") + "• " + raw.substring(raw.indexOf("کن")+2).trim() + "\n").apply(); talk("ok"); return true; }
    if (c(s,"یادداشتها","یادداشت ها")) { android.widget.Toast.makeText(this, prefs().getString("note","یادداشتی نیست"), 1).show(); talk("ok"); return true; }
    if (said(s,"ما(ژ|ش|ج|ز|چ)(و|ا)?ل.?|ماژو|ماشو|مدول|ماجرا") && !c(s,"ببند","زنگ")) { Mouse.stop(); go(new Intent(this, Magic.class).putExtra("p","nur.html").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)); talk("nur"); return true; }
    if (said(s,"موس|ماوس|موز|موش|موسی|موسه|موص|موث|مووس|بوس")) {
      if (c(s,"ببند","خاموش","قطع","بسه")) Mouse.stop(); else if (ready()) Mouse.start(Hands.me);
      talk("ok"); return true; }
    if (said(s,"راد|رعد|رات|اراد|رادو") && !c(s,"ببند")) { Mouse.stop(); go(new Intent(this, Magic.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)); talk("magic"); return true; }
    if (game == 1) {
      String[] items = {"سنگ","کاغذ","قیچی"};
      for (int u = 0; u < 3; u++) if (s.contains(items[u])) {
        int me = (int)(Math.random()*3), r = (u - me + 3) % 3;
        talk("rps" + me, r == 0 ? "tie" : r == 1 ? "youwin" : "iwin"); return true;
      }
    }
    if (game == 2 && number(s) > 0) {
      int n = number(s); tries++;
      if (n == secret) { game = 0; talk("correct", "n" + Math.min(tries,100), "tries"); }
      else talk(n < secret ? "higher" : "lower");
      return true;
    }
    if (c(s,"حدس عدد","عدد حدس")) { game = 2; tries = 0; secret = 1 + (int)(Math.random()*20); talk("guess"); return true; }
    if (c(s,"بازی کن","سنگ کاغذ")) { game = 1; talk("rps"); return true; }
    if (c(s,"تمومه","بسه")) { game = 0; talk("ok"); return true; }
    Calendar now = Calendar.getInstance(); int hour = now.get(Calendar.HOUR_OF_DAY);
    if (c(s,"ساعت چن","ساعت چند")) { talk("saat", "n" + hour, "va", "n" + now.get(Calendar.MINUTE), "daghighe"); return true; }
    if (c(s,"چند درصد","شارژ چ","چقدر شارژ")) {
      talk("n" + getSystemService(android.os.BatteryManager.class).getIntProperty(4), "darsad"); return true; }
    if (c(s,"تایمر") && number(s) > 0) {
      go(new Intent("android.intent.action.SET_TIMER").putExtra("android.intent.extra.alarm.LENGTH", number(s) * (s.contains("ثانیه") ? 1 : 60)).putExtra("android.intent.extra.alarm.SKIP_UI", true));
      talk("ok"); return true; }
    if (c(s,"صدا") && c(s,"زیاد","کم")) {
      android.media.AudioManager a = getSystemService(android.media.AudioManager.class);
      for (int i = 0; i < 3; i++) a.adjustStreamVolume(3, s.contains("زیاد") ? 1 : -1, 1);
      talk("ok"); return true; }
    if (c(s,"اهنگ","موزیک") && !c(s,"باز کن")) {
      quiet(false);
      media(c(s,"بعدی") ? 87 : c(s,"قبلی") ? 88 : c(s,"قطع","وایسا","نگه") ? 127 : 126); finish("ok", null); return true; }
    if (c(s,"اسکرین")) return global(9);
    if (c(s,"قفل کن")) return global(8);
    if (c(s,"اعلان","نوتیف")) return global(4);
    if (c(s,"برگرد")) return global(1);
    if (c(s,"صفحه اصلی","برو خونه")) return global(2);
    if (c(s,"جوک","بخندون")) { talk("joke" + (int)(Math.random()*4)); return true; }
    if (c(s,"سلام")) { talk(hour < 12 ? "morning" : hour < 18 ? "noon" : "night"); return true; }
    if (c(s,"خوبی","چطوری")) { talk("fine"); return true; }
    if (c(s,"اسمت چیه","کی هستی")) { talk("me"); return true; }
    if (c(s,"دوستت دارم","دوست دارم","دمت گرم","مرسی","ممنون")) { talk("love"); return true; }
    if (c(s,"چیکار","چه کار","بلدی")) { talk("help"); return true; }
    return false;
  }
  void openCamera() {
    camOpen = true; Mouse.stop();
    try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (Exception e) { camOpen = false; onError(e); }
  }
  void wentHome() { viewing = false; if (camOpen) { camOpen = false; robot.hide(); } }
  void finish(String file, Runnable then) {
    awake = true; robot.mood = file.startsWith("no") ? 2 : 1; robot.show(); stay();
    play(file, () -> { if (then != null) then.run(); });
  }
  void play(String file, Runnable then) {
    if (file.equals("ok")) { h.postDelayed(then, 250); return; }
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
    dead = true; quiet(false); Mouse.stop(); h.removeCallbacks(alive); unregisterReceiver(battery); self = null; running = false; say("خاموش"); h.removeCallbacksAndMessages(null); robot.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
    if (lock.isHeld()) lock.release();
  }
}
