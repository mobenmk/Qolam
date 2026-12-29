package ir.moben.qolam;
import android.app.*; import android.content.*; import android.hardware.camera2.CameraManager;
import android.media.*; import android.os.*; import android.provider.*; import android.widget.Toast;
import org.json.JSONObject; import org.vosk.*; import org.vosk.android.*;
import java.io.File; import java.util.Map;

public class GholamService extends Service implements RecognitionListener {
  Model model; SpeechService speech; Island island; boolean awake, busy, dead;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable sleep = () -> { awake = false; island.hide(); };
  public IBinder onBind(Intent i) { return null; }
  public void onCreate() {
    super.onCreate();
    getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("g","غلام",2));
    startForeground(1, new Notification.Builder(this,"g").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("غلام گوش به زنگ است").build());
    island = new Island(this);
    StorageService.unpack(this, "model-fa", "model", m -> {
      if (dead) return;
      try { model = m; speech = new SpeechService(new Recognizer(m,16000f),16000f); speech.startListening(this);
        Toast.makeText(this,"غلام آماده است",0).show(); }
      catch (Exception e) { onError(e); }
    }, this::onError);
  }
  void heard(String json, boolean last) {
    if (busy) return;
    String s = MainActivity.norm(new JSONObjectSafe(json).get(last ? "text" : "partial"));
    if (s.isEmpty()) return;
    if (!awake) { if (s.contains("غلام")) { awake = true; island.show("جانم در خدمتم"); reply("hello","جانم در خدمتم"); timeout(); } return; }
    if (last) run(s);
  }
  void timeout() { h.removeCallbacks(sleep); h.postDelayed(sleep, 9000); }
  void run(String s) {
    Intent i = null; String key = null;
    for (Map.Entry<String,?> e : getSharedPreferences("cmd",0).getAll().entrySet())
      if (s.contains(e.getKey())) { i = getPackageManager().getLaunchIntentForPackage((String)e.getValue()); key = MainActivity.key(e.getKey()); }
    if (i == null) {
      if (s.contains("دوربین")) { i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); key = MainActivity.key("دوربین رو باز کن"); }
      else if (s.contains("تنظیمات")) i = new Intent(Settings.ACTION_SETTINGS);
      else if (s.contains("چراغ")) {
        try { CameraManager c = getSystemService(CameraManager.class); c.setTorchMode(c.getCameraIdList()[0], !s.contains("خاموش")); }
        catch (Exception e) { onError(e); }
        done("r_torch", "چشم"); return;
      } else if (s.contains("خداحافظ") || s.contains("برو")) { sleep.run(); return; }
      else { if (!s.equals("غلام")) island.show("متوجه نشدم: " + s); return; }
    }
    try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { onError(e); }
    done(key, "چشم");
  }
  void done(String key, String say) {
    h.removeCallbacks(sleep); island.show(say); reply(key, say); h.postDelayed(sleep, 2500);
  }
  void reply(String key, String say) {
    busy = true; if (speech != null) speech.setPause(true);
    Runnable resume = () -> { busy = false; if (speech != null) speech.setPause(false); };
    File f = new File(getFilesDir(), key+".m4a");
    try {
      if (f.exists()) { MediaPlayer p = new MediaPlayer(); p.setDataSource(f.getPath()); p.prepare(); p.setOnCompletionListener(x -> { x.release(); resume.run(); }); p.start(); return; }
      new ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_ACK, 200);
    } catch (Exception e) {}
    h.postDelayed(resume, 500);
  }
  public void onPartialResult(String s) { heard(s,false); }
  public void onResult(String s) { heard(s,true); }
  public void onFinalResult(String s) {}
  public void onTimeout() {}
  public void onError(Exception e) { Toast.makeText(this,"خطا: "+e.getMessage(),1).show(); }
  public void onDestroy() {
    dead = true; h.removeCallbacksAndMessages(null); island.remove();
    if (speech != null) { speech.stop(); speech.shutdown(); }
  }
  static class JSONObjectSafe {
    String j; JSONObjectSafe(String j) { this.j = j; }
    String get(String k) { try { return new JSONObject(j).optString(k); } catch (Exception e) { return ""; } }
  }
}
