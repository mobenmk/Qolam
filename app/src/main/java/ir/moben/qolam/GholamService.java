package ir.moben.qolam;
import android.app.*; import android.content.Intent; import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer; import android.speech.*; import android.hardware.camera2.CameraManager; import android.os.*; import android.provider.MediaStore;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*; import org.vosk.android.RecognitionListener;

public class GholamService extends Service implements RecognitionListener {
  static boolean running; static String status = "خاموش"; static Runnable ui;
  Model model; SpeechService speech; Robot robot; boolean awake, busy, dead, online; SpeechRecognizer google; int mood; PowerManager.WakeLock lock;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; robot.hide(); local(); };
  public IBinder onBind(Intent i) { return null; }
  public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
  void say(String s) { status = s; if (ui != null) ui.run(); }
  public void onCreate() {
    super.onCreate(); running = true; say("دارم آماده می‌شم...");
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
  String any(String k) { return k + (int)(Math.random()*3); }
  void heard(String json, String field) {
    if (busy || online) return;
    String s;
    try { s = norm(new JSONObject(json).optString(field)); } catch (Exception e) { return; }
    if (s.isEmpty()) return;
    say("شنیدم: " + s);
    boolean name = s.matches(".*(غلام|قلام|غلوم|قلوم|گلام|غولام|علام|غلا م|غلامه).*");
    if ((awake || name) && command(s, field.equals("text"))) return;
    if (!awake && name) {
      awake = true;
      mood = has(s,"اقا","جناب") ? 1 : s.matches("(.* )?(هو|هاو|اوی|هی|او|ای|هوی) .*") ? 2 : mood == 2 ? 2 : 0;
      robot.mood = mood; robot.show();
      play(any(mood == 1 ? "h" : mood == 2 ? "a" : "f"), this::listenOnline);
      h.removeCallbacks(sleep); h.postDelayed(sleep, 10000);
    }
  }
  boolean command(String s, boolean last) {
    boolean cam = has(s,"دوربین","دور بین","کمره","کامره");
    if (has(s,"خاموش شو","خاموش شه","گل شو","خداحافظ")) { finish("bye", this::stopSelf); return true; }
    if (has(s,"ببخش","معذرت","دمت گرم","ممنون","تشکر")) { mood = robot.mood = 1; finish("sorry", null); return true; }
    if (s.contains("چراغ") && has(s,"روشن","خاموش","بند","گل")) {
      try { CameraManager c = getSystemService(CameraManager.class); c.setTorchMode(c.getCameraIdList()[0], !has(s,"خاموش","بند","گل")); } catch (Exception e) { onError(e); }
      ok(); return true;
    }
    if (cam && has(s,"ببند","بسته","بند کن")) { go(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); ok(); return true; }
    if (s.contains("عکس") && has(s,"بگیر","بگی","بنداز","بردار")) {
      go(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); ok();
      new Handler(Looper.getMainLooper()).postDelayed(() -> { if (Hands.me != null) Hands.me.shoot(); }, 2500);
      return true;
    }
    if (cam && (last || has(s,"باز","واز","روشن"))) { go(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); ok(); return true; }
    return false;
  }
  void go(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { onError(e); } }
  void ok() { finish(mood == 2 ? "ao" : any("o"), null); }
  void finish(String file, Runnable then) {
    awake = false; h.removeCallbacks(sleep); robot.show();
    play(file, () -> { local(); if (then != null) then.run(); else h.postDelayed(sleep, 1500); });
  }
  void local() {
    if (google != null) { google.destroy(); google = null; }
    if (online && speech != null && !dead) { online = false; speech.reset(); speech.startListening(this); }
  }
  void listenOnline() {
    if (!awake || dead || speech == null || !SpeechRecognizer.isRecognitionAvailable(this)) return;
    online = true; speech.stop();
    google = SpeechRecognizer.createSpeechRecognizer(this);
    google.setRecognitionListener(new android.speech.RecognitionListener() {
      public void onResults(Bundle b) {
        java.util.ArrayList<String> all = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (all != null) for (String x : all) { say("شنیدم: " + x); if (command(norm(x), true)) return; }
        local();
      }
      public void onError(int code) { local(); }
      public void onReadyForSpeech(Bundle b) {} public void onBeginningOfSpeech() {} public void onRmsChanged(float f) {}
      public void onBufferReceived(byte[] x) {} public void onEndOfSpeech() {} public void onPartialResults(Bundle b) {} public void onEvent(int t, Bundle b) {}
    });
    google.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR").putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5));
  }
  void play(String file, Runnable then) {
    busy = true; robot.talking = true; if (speech != null) speech.setPause(true);
    Runnable resume = () -> { busy = false; robot.talking = false; if (speech != null) { speech.reset(); speech.setPause(false); } then.run(); };
    try (AssetFileDescriptor a = getAssets().openFd(file + ".wav")) {
      MediaPlayer p = new MediaPlayer(); p.setDataSource(a.getFileDescriptor(), a.getStartOffset(), a.getLength());
      p.prepare(); p.setOnCompletionListener(x -> { x.release(); resume.run(); });
      p.setPlaybackParams(p.getPlaybackParams().setPitch(mood == 1 ? 1.12f : mood == 2 ? 0.85f : 1f)); p.start();
    } catch (Exception e) { onError(e); h.post(resume); }
  }
  public void onPartialResult(String s) { heard(s,"partial"); }
  public void onResult(String s) { heard(s,"text"); }
  public void onFinalResult(String s) {}
  public void onTimeout() {}
  public void onError(Exception e) { say("خطا: " + e.getMessage()); }
  public void onDestroy() {
    dead = true; if (google != null) google.destroy(); running = false; say("خاموش"); h.removeCallbacksAndMessages(null); robot.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
    if (lock.isHeld()) lock.release();
  }
}
