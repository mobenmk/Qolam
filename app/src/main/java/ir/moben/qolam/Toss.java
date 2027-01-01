package ir.moben.qolam;
import android.content.*; import android.graphics.*; import android.net.Uri; import android.net.wifi.WifiManager;
import android.os.*; import android.provider.MediaStore; import android.util.*; import android.util.Base64; import android.webkit.*;
import java.io.*; import java.net.*; import java.util.*;

public class Toss extends Magic {
  volatile boolean alive; volatile InetAddress peer; ServerSocket server; DatagramSocket udp; WifiManager.MulticastLock lock;
  final String me = UUID.randomUUID().toString().substring(0,8);
  protected void onCreate(Bundle b) {
    getIntent().putExtra("p", "none");
    super.onCreate(b);
    web.addJavascriptInterface(this.new Bridge(), "B");
    web.loadUrl("https://app.local/toss.html");
    lock = ((WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE)).createMulticastLock("q"); lock.acquire();
    alive = true;
    new Thread(this::serve).start(); new Thread(this::listen).start(); new Thread(this::shout).start();
  }
  Uri uri(String id, boolean video) { return Uri.withAppendedPath(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id); }
  String dataUrl(Uri u, int size) {
    try {
      Bitmap m = getContentResolver().loadThumbnail(u, new Size(size, size), null);
      ByteArrayOutputStream o = new ByteArrayOutputStream(); m.compress(Bitmap.CompressFormat.JPEG, 85, o);
      return "data:image/jpeg;base64," + Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    } catch (Exception e) { return ""; }
  }
  void js(String code) { runOnUiThread(() -> { if (alive) web.evaluateJavascript(code, null); }); }
  class Bridge {
    @JavascriptInterface public String list() {
      StringBuilder s = new StringBuilder("["); int n = 0;
      try (android.database.Cursor c = getContentResolver().query(MediaStore.Files.getContentUri("external"), new String[]{"_id","media_type"}, "media_type IN (1,3)", null, "date_added DESC")) {
        while (c != null && n < 300 && c.moveToNext()) s.append(n++ > 0 ? "," : "").append("[\"").append(c.getString(0)).append("\",").append(c.getInt(1) == 3 ? 1 : 0).append(']');
      } catch (Exception e) {}
      return s.append("]").toString();
    }
    @JavascriptInterface public String thumb(String id, int video) { return dataUrl(uri(id, video == 1), 300); }
    @JavascriptInterface public void send(String files) {
      InetAddress to = peer;
      new Thread(() -> {
        boolean ok = true;
        for (String f : files.split(",")) {
          String[] p = f.split(":"); Uri u = uri(p[0], p[1].equals("1"));
          try (Socket s = new Socket(); InputStream in = getContentResolver().openInputStream(u)) {
            s.connect(new InetSocketAddress(to, 47811), 4000);
            DataOutputStream out = new DataOutputStream(s.getOutputStream()); out.writeUTF(getContentResolver().getType(u));
            byte[] buf = new byte[65536]; for (int n; (n = in.read(buf)) > 0;) out.write(buf, 0, n);
            s.shutdownOutput(); ok &= s.getInputStream().read() == 1;
          } catch (Exception e) { ok = false; }
        }
        js("sent(" + ok + ")");
      }).start();
    }
  }
  int count;
  void serve() {
    try { server = new ServerSocket(47811); } catch (Exception e) { return; }
    while (alive) try (Socket s = server.accept()) {
      s.setSoTimeout(15000);
      DataInputStream in = new DataInputStream(s.getInputStream()); String mime = in.readUTF();
      boolean video = mime.startsWith("video/");
      if (!video && !mime.startsWith("image/")) continue;
      ContentValues v = new ContentValues();
      v.put("_display_name", "nova_" + System.currentTimeMillis()); v.put("mime_type", mime); v.put("relative_path", (video ? "Movies" : "Pictures") + "/Nova");
      Uri u = getContentResolver().insert(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
      boolean done = false;
      try (OutputStream o = getContentResolver().openOutputStream(u)) {
        byte[] buf = new byte[65536]; long total = 0;
        for (int n; (n = in.read(buf)) > 0;) { o.write(buf, 0, n); total += n; if (total > 1_000_000_000L) throw new IOException(); }
        done = true;
      } finally { if (!done) getContentResolver().delete(u, null, null); }
      s.getOutputStream().write(1); js("got(" + (++count) + ")");
    } catch (Exception e) {}
  }
  void listen() {
    try {
      udp = new DatagramSocket(47812); byte[] buf = new byte[200];
      while (alive) {
        DatagramPacket p = new DatagramPacket(buf, buf.length); udp.receive(p);
        String[] m = new String(buf, 0, p.getLength(), "UTF-8").split("\\|");
        if (m.length == 3 && m[0].equals("QOLAM") && !m[1].equals(me)) { peer = p.getAddress(); js("peer('" + m[2].replaceAll("[^A-Za-z0-9 _-]", "") + "')"); }
      }
    } catch (Exception e) {}
  }
  void shout() {
    try (DatagramSocket s = new DatagramSocket()) {
      s.setBroadcast(true); byte[] d = ("QOLAM|" + me + "|" + Build.MODEL).getBytes("UTF-8");
      while (alive) {
        List<InetAddress> to = new ArrayList<>(); to.add(InetAddress.getByName("255.255.255.255"));
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
          for (InterfaceAddress a : n.getInterfaceAddresses()) if (a.getBroadcast() != null) to.add(a.getBroadcast());
        for (InetAddress a : to) try { s.send(new DatagramPacket(d, d.length, a, 47812)); } catch (Exception e) {}
        Thread.sleep(1500);
      }
    } catch (Exception e) {}
  }
  protected void onDestroy() {
    alive = false;
    try { server.close(); } catch (Exception e) {}
    try { udp.close(); } catch (Exception e) {}
    if (lock != null && lock.isHeld()) lock.release();
    super.onDestroy();
  }
}
