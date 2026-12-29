package ir.moben.qolam;
import android.app.*; import android.content.Intent; import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer; import android.hardware.camera2.CameraManager; import android.os.*; import android.provider.MediaStore;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*; import org.vosk.android.RecognitionListener;

public class GholamService extends Service implements RecognitionListener {
  static boolean running; static String status = "خاموش"; static Runnable ui;
  Model model; SpeechService speech; Robot robot; boolean awake, busy, dead, camOpen; static GholamService self; PowerManager.WakeLock lock;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; if (!camOpen) robot.hide(); };
  public IBinder onBind(Intent i) { return null; }
  public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  void say(String s) { status = s; if (ui != null) ui.run(); }
  public void onCreate() {
    super.onCreate(); running = true; self = this; say("دارم آماده می‌شم...");
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("g","غلام",2));
    startForeground(1, new Notification.Builder(this,"g").setSmallIcon(R.drawable.icon).setContentTitle("غلام آماده‌ست").build());
    lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qolam:l"); lock.acquire();
    robot = new Robot(this);
    StorageService.unpack(this, "model-fa", "model", m -> {
      if (dead) return;
      try { model = m; speech = new SpeechService(new Recognizer(m,16000f),16000f); speech.startListening(this); say("آماده‌ام، بگو: غلام"); }
      catch (Exception e) { onError(e); }
    }, this::onError);
  }
  static String norm(String s) { return s.replace('ي','ی').replace('ك','ک').replace('آ','ا').replace("\u200c"," ").trim(); }
  static boolean has(String s, String... words) { for (String w : words) if (s.contains(w)) return true; return false; }
  void heard(String json, String field) {
    if (busy) return;
    String s;
    try { s = norm(new JSONObject(json).optString(field)); } catch (Exception e) { return; }
    if (s.isEmpty()) return;
    boolean name = s.matches(".*(غلام|قلام|غلم|غلوم|قلوم|گلام|غولام|علام|کلام).*");
    if (field.equals("partial")) {
      if (name && !awake) { robot.show(); h.removeCallbacks(sleep); h.postDelayed(sleep, 8000); }
      return;
    }
    say("شنیدم: " + s);
    if (!awake && !name && !camOpen) return;
    if (command(s, awake || name)) return;
    if (name) { awake = true; robot.show(); play("hello", () -> {}); h.removeCallbacks(sleep); h.postDelayed(sleep, 10000); }
  }
  boolean command(String s, boolean called) {
    boolean cam = has(s,"دوربین","دور بین","دربین","دوبین","کمره","کامره");
    if (called && has(s,"بخواب","بخاب","خاموش شو","خاموش شه")) { camOpen = false; finish("bye", this::stopSelf); return true; }
    if (has(s,"ببند","بسته","بند کن")) {
      camOpen = false;
      if (Hands.me != null) Hands.me.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
      finish("ok", null); return true;
    }
    if (s.contains("عکس") && has(s,"بگیر","بگی","بنداز","بردار")) {
      int wait = camOpen ? 400 : 2500;
      if (!camOpen) openCamera();
      finish("ok", null);
      new Handler(Looper.getMainLooper()).postDelayed(() -> { if (Hands.me != null) Hands.me.shoot(); }, wait);
      return true;
    }
    if (!called) return false;
    if (s.contains("چراغ")) {
      try { CameraManager c = getSystemService(CameraManager.class); c.setTorchMode(c.getCameraIdList()[0], !has(s,"خاموش","بند","گل")); } catch (Exception e) { onError(e); }
      finish("ok", null); return true;
    }
    if (cam) { openCamera(); finish("ok", null); return true; }
    return false;
  }
  void openCamera() {
    camOpen = true;
    try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (Exception e) { camOpen = false; onError(e); }
  }
  void wentHome() { if (camOpen) { camOpen = false; robot.hide(); } }
  void finish(String file, Runnable then) {
    awake = false; h.removeCallbacks(sleep); robot.show();
    play(file, () -> { if (then != null) then.run(); else h.postDelayed(sleep, 1500); });
  }
  void play(String file, Runnable then) {
    busy = true; robot.talking = true; if (speech != null) speech.setPause(true);
    Runnable resume = () -> { busy = false; robot.talking = false; if (speech != null) { speech.reset(); speech.setPause(false); } then.run(); };
    try (AssetFileDescriptor a = getAssets().openFd(file + ".wav")) {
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
    dead = true; self = null; running = false; say("خاموش"); h.removeCallbacksAndMessages(null); robot.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
    if (lock.isHeld()) lock.release();
  }
}
