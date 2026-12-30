package ir.moben.qolam;
import android.app.Activity; import android.os.Bundle; import android.webkit.*;

public class Magic extends Activity {
  WebView web;
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (checkSelfPermission("android.permission.CAMERA") != 0) requestPermissions(new String[]{"android.permission.CAMERA"}, 1);
    getWindow().addFlags(128);
    getWindow().getDecorView().setSystemUiVisibility(5894);
    web = new WebView(this); setContentView(web);
    setup(web);
    String page = getIntent().getStringExtra("p");
    web.loadUrl("https://app.local/" + (page == null ? "index.html" : page));
  }
  static void setup(WebView web) {
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setMediaPlaybackRequiresUserGesture(false);
    web.setWebChromeClient(new WebChromeClient() {
      public void onPermissionRequest(PermissionRequest r) { r.grant(r.getResources()); }
    });
    web.setWebViewClient(new WebViewClient() {
      public WebResourceResponse shouldInterceptRequest(WebView w, WebResourceRequest r) {
        if (!"app.local".equals(r.getUrl().getHost())) return null;
        String p = r.getUrl().getPath().substring(1);
        String type = p.endsWith("html") ? "text/html" : p.endsWith("js") || p.endsWith("mjs") ? "text/javascript" : p.endsWith("wasm") ? "application/wasm" : "application/octet-stream";
        try { return new WebResourceResponse(type, "UTF-8", web.getContext().getAssets().open("magic/" + p)); }
        catch (Exception e) { return null; }
      }
    });
  }
  public void onRequestPermissionsResult(int c, String[] p, int[] g) { web.reload(); }
  protected void onStop() { super.onStop(); finish(); }
  protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
