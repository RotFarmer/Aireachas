package com.rotfarmer.mindfulness;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Shows the bundled page and installs updates published in the app's repository. */
public class MainActivity extends Activity {
    /** A private address served from the APK. Never change it: saved data belongs to it. */
    static final String HOST = "mindfulness.app.local";
    static final String UPDATES = "https://raw.githubusercontent.com/RotFarmer/Aireachas/";
    static WeakReference<MainActivity> live = new WeakReference<MainActivity>(null);
    WebView web;
    volatile boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        live = new WeakReference<MainActivity>(this);
        if ((getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES)
            getWindow().getDecorView().setSystemUiVisibility(0x2000 | 0x10); // dark icons on the light status and navigation bars
        web = new WebView(this);
        web.setBackgroundColor(0);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.setWebViewClient(new Pages());
        setContentView(web);
        if (b == null || web.restoreState(b) == null) web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); web.saveState(b); }
    @Override protected void onPause() { super.onPause(); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onDestroy() { web.destroy(); web = null; super.onDestroy(); }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    static void tell(final String state, final int n) {
        final MainActivity a = live.get();
        if (a == null) return;
        a.runOnUiThread(new Runnable() { public void run() {
            if (a.web != null) a.web.evaluateJavascript("window.onUpdate&&onUpdate('" + state + "'," + n + ")", null);
        }});
    }

    class Pages extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!HOST.equals(u.getHost())) return null;
            String p = u.getPath().substring(1);
            String type = p.endsWith(".html") ? "text/html" : p.endsWith(".css") ? "text/css" : p.endsWith(".woff2") ? "font/woff2" : "application/octet-stream";
            try {
                return new WebResourceResponse(type, type.startsWith("text/") ? "utf-8" : null, getAssets().open(p));
            } catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
            }
        }
        @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
            return !HOST.equals(Uri.parse(url).getHost());
        }
    }

    class Bridge {
        final AtomicFile data = new AtomicFile(new File(getFilesDir(), "data.json"));

        /** Everything saved so far, or "" before the first save. */
        @JavascriptInterface public String load() throws IOException {
            synchronized (data) {
                if (!data.getBaseFile().exists() && !new File(data.getBaseFile() + ".bak").exists()) return "";
                return new String(data.readFully(), "UTF-8");
            }
        }

        /** Returns only once the data is on disk. */
        @JavascriptInterface public boolean store(String json) {
            synchronized (data) {
                FileOutputStream out = null;
                try {
                    out = data.startWrite();
                    out.write(json.getBytes("UTF-8"));
                    data.finishWrite(out);
                    return true;
                } catch (IOException e) {
                    Log.w("Mindfulness", "Save failed", e);
                    if (out != null) data.failWrite(out);
                    return false;
                }
            }
        }

        @JavascriptInterface public void update(final String path, final String sha256) {
            if (busy) return;
            busy = true;
            new Thread() { @Override public void run() {
                try {
                    if (!mayInstall()) {
                        tell("allow", 0);
                        startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + getPackageName())));
                    } else if (!path.matches("[\\w.-]+/dist/[\\w-]+\\.apk")) {
                        throw new IOException("Unexpected path " + path);
                    } else {
                        install(download(UPDATES + path, sha256));
                    }
                } catch (Exception e) {
                    Log.w("Mindfulness", "Update failed", e);
                    tell("error", 0);
                } finally { busy = false; }
            }}.start();
        }
    }

    /** PackageManager.canRequestPackageInstalls, newer than the SDK this is compiled against. */
    boolean mayInstall() throws Exception {
        return (Boolean) getPackageManager().getClass().getMethod("canRequestPackageInstalls").invoke(getPackageManager());
    }

    File download(String url, String want) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Accept-Encoding", "identity");
        File f = new File(getCacheDir(), "update.apk");
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            long all = c.getContentLength(), got = 0;
            int shown = -1, n;
            byte[] b = new byte[16384];
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(f)) {
                while ((n = in.read(b)) > 0) {
                    out.write(b, 0, n);
                    d.update(b, 0, n);
                    got += n;
                    int pct = all > 0 ? (int) (got * 100 / all) : 0;
                    if (pct != shown) tell("progress", shown = pct);
                }
            }
        } finally { c.disconnect(); }
        StringBuilder h = new StringBuilder();
        for (byte x : d.digest()) h.append(String.format("%02x", x));
        if (!h.toString().equals(want)) throw new IOException("Checksum mismatch");
        return f;
    }

    /** Android itself also refuses any APK not signed with this app's key. */
    void install(File f) throws Exception {
        PackageInstaller pi = getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(getPackageName());
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("app", 0, f.length())) {
                byte[] b = new byte[16384];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
                s.fsync(out);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 /* FLAG_MUTABLE */ : 0);
            s.commit(PendingIntent.getBroadcast(this, id, new Intent(this, InstallReceiver.class), flags).getIntentSender());
        }
    }
}
