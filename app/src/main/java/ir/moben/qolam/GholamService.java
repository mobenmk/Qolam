package ir.moben.qolam;
import android.app.*; import android.content.Intent; import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer; import android.os.*; import android.provider.MediaStore;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*;

public class GholamService extends Service implements RecognitionListener {
  static boolean running; static String status = "خاموش"; static Runnable ui;
  Model model; SpeechService speech; Robot robot; boolean awake, busy, dead; PowerManager.WakeLock lock;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; robot.hide(); };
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
  void heard(String json, String field) {
    if (busy) return;
    String s;
    try { s = new JSONObject(json).optString(field).replace('ي','ی').replace('ك','ک').trim(); } catch (Exception e) { return; }
    if (s.isEmpty()) return;
    say("شنیدم: " + s);
    boolean camera = s.contains("دوربین") || s.contains("دور بین");
    boolean name = s.matches(".*(غلام|قلام|غلوم|گلام|غولام|غلا م).*");
    if ((awake || name) && camera) { open(); return; }
    if (!awake && name) { awake = true; robot.show(); play("hello.wav"); h.removeCallbacks(sleep); h.postDelayed(sleep, 9000); }
  }
  void open() {
    awake = false; h.removeCallbacks(sleep); robot.show(); play("ok.wav");
    try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (Exception e) { onError(e); }
    h.postDelayed(sleep, 2500);
  }
  void play(String file) {
    busy = true; robot.talking = true; if (speech != null) speech.setPause(true);
    Runnable resume = () -> { busy = false; robot.talking = false; if (speech != null) { speech.reset(); speech.setPause(false); } };
    try (AssetFileDescriptor a = getAssets().openFd(file)) {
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
    dead = true; running = false; say("خاموش"); h.removeCallbacksAndMessages(null); robot.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
    if (lock.isHeld()) lock.release();
  }
}
