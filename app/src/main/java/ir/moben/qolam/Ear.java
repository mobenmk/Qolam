package ir.moben.qolam;
import android.media.*; import android.media.audiofx.*; import android.os.*;
import org.vosk.Recognizer; import org.vosk.android.RecognitionListener;

// own microphone loop: echo and noise removal, shorter chunks
class Ear {
  final Recognizer rec; volatile Recognizer en; java.util.function.Consumer<String> onEnglish; final Handler h = new Handler(Looper.getMainLooper());
  volatile boolean run, paused, clear; Thread t;
  Ear(Recognizer r) { rec = r; }
  void startListening(RecognitionListener l) {
    run = true;
    t = new Thread(() -> {
      try {
        AudioRecord a = new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
          .setAudioFormat(new AudioFormat.Builder().setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
          .setBufferSizeInBytes(32000).setPrivacySensitive(false).build();
        int id = a.getAudioSessionId();
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(id).setEnabled(true);
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(id).setEnabled(true);
        short[] buf = new short[1600]; float level = 3000;
        a.startRecording();
        while (run) {
          int n = a.read(buf, 0, buf.length);
          if (n <= 0 || paused) continue;
          if (clear) { clear = false; rec.reset(); if (en != null) en.reset(); }
          int peak = 0;
          for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs(buf[i]));
          level = Math.max(peak, level * 0.97f);
          float gain = level > 500 ? Math.max(1f, Math.min(6f, 14000f / level)) : 1f;
          for (int i = 0; i < n; i++) buf[i] = (short)Math.max(-32768, Math.min(32767, buf[i] * gain));
          boolean end = rec.acceptWaveForm(buf, n);
          Recognizer e2 = en;
          if (e2 != null && e2.acceptWaveForm(buf, n)) { String j = e2.getResult(); h.post(() -> { if (run && !paused) onEnglish.accept(j); }); }
          String json = end ? rec.getResult() : rec.getPartialResult();
          h.post(() -> { if (!run || paused) return; if (end) l.onResult(json); else l.onPartialResult(json); });
        }
        a.release();
      } catch (Exception e) { h.post(() -> l.onError(e)); }
    });
    t.start();
  }
  void setPause(boolean p) { paused = p; }
  void reset() { clear = true; }
  void stop() { run = false; try { if (t != null) t.join(1000); } catch (Exception e) {} }
  void shutdown() { stop(); }
}
