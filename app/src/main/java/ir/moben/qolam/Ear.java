package ir.moben.qolam;
import android.media.*; import android.media.audiofx.*; import android.os.*;
import org.vosk.Recognizer; import org.vosk.android.RecognitionListener;

// own microphone loop: echo and noise removal, shorter chunks
class Ear {
  final Recognizer rec; final Handler h = new Handler(Looper.getMainLooper());
  volatile boolean run, paused, clear; Thread t;
  Ear(Recognizer r) { rec = r; }
  void startListening(RecognitionListener l) {
    run = true;
    t = new Thread(() -> {
      try {
        AudioRecord a = new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
          .setAudioFormat(new AudioFormat.Builder().setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
          .setBufferSizeInBytes(32000).setPrivacySensitive(false).build();
        int id = a.getAudioSessionId();
        if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(id).setEnabled(true);
        if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(id).setEnabled(true);
        if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(id).setEnabled(true);
        short[] buf = new short[1600];
        a.startRecording();
        while (run) {
          int n = a.read(buf, 0, buf.length);
          if (n <= 0 || paused) continue;
          if (clear) { clear = false; rec.reset(); }
          boolean end = rec.acceptWaveForm(buf, n);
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
