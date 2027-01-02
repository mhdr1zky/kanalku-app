package com.layaranak.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import org.json.JSONObject;

public class MainActivity extends Activity {
    /** YouTube meminta pemutar tertanam menyebut identitas aplikasinya lewat Referer. */
    private static final String ORIGIN = "https://com.layaranak.tv";
    private WebView web;
    private FrameLayout root;
    private Core core;
    private PusatTV pusat;
    private Feed feed;
    private int profilRam;
    private Status status;
    private Kanal kanal;
    private Hadir hadir;
    private Core.Store store;
    private volatile Unduh unduh;
    private final java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(3);
    private volatile PhoneServer server;
    private volatile boolean foreground;
    /** Hanya halaman kita yang tahu kunci ini; iframe YouTube tidak bisa memanggil jembatan. */
    private final String key = UUID.randomUUID().toString();

    private boolean pribadi() {
        try { getAssets().open("pribadi.txt").close(); return true; } catch (java.io.IOException e) { return false; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final SharedPreferences p = getSharedPreferences("layar", MODE_PRIVATE);
        store = new Core.Store() {
            public String get(String k) { return p.getString(k, null); }
            public void put(String k, String v) { p.edit().putString(k, v).apply(); }
        };
        feed = new Feed(store, kunciApi(), getPackageName(), sidik());
        status = new Status(store, pribadi(), namaVersi());
        String db = "";
        try { db = new String(asset("kanal.json"), "UTF-8"); } catch (IOException e) { /* hanya nama @ dan pencarian luas */ }
        kanal = new Kanal(store, db);
        feed.atur(kanal, status.luas(), status.batasLuas());
        hadir = new Hadir(store, namaVersi());
        core = new Core(store, new Core.Clock() {
            public long now() { return System.currentTimeMillis(); }
            public int menit() { java.util.Calendar k = java.util.Calendar.getInstance(); return k.get(java.util.Calendar.HOUR_OF_DAY) * 60 + k.get(java.util.Calendar.MINUTE); }
            public String day() { return hari(); }
        });
        pusat = new PusatTV(this, core, () -> {
            if (web != null && foreground) js("window.App&&App.start()");
        });
        // Bila aplikasi mati dalam semenit pertama, anggap perangkatnya tidak kuat dan mulai dengan latar diam.
        if ("1".equals(p.getString("mulai", "0"))) p.edit().putString("lemah", "1").apply();
        profilRam = "1".equals(p.getString("lemah", "0")) ? 0 : kelasRam();
        core.setLemah(profilRam == 0);
        p.edit().putString("mulai", "1").commit();
        aman = new Runnable() { public void run() { p.edit().putString("mulai", "0").apply(); } };
        utas.postDelayed(aman, 60000);
        try { web = new WebView(this); } catch (RuntimeException e) {
            android.widget.TextView t = new android.widget.TextView(this);
            t.setTextSize(24);
            t.setPadding(64, 64, 64, 64);
            t.setText("TV ini belum punya Android System WebView. Pasang atau perbarui lewat Play Store, lalu buka lagi KanalKu.");
            t.append("\n\nTekan OK untuk kembali ke beranda bawaan.");
            t.setFocusable(true);
            t.setOnClickListener(v -> pusat.restoreHome());
            setContentView(t);
            t.requestFocus();
            return;
        }
        web.setBackgroundColor(0xFF00205E);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            // Tidak ada tautan yang boleh membawa anak keluar dari aplikasi.
            // Iframe pemutar YouTube tetap boleh dimuat.
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String u) {
                return !u.startsWith("https://www.youtube.com/embed/")
                    && !u.startsWith("https://www.youtube-nocookie.com/embed/");
            }
        });
        // Tekan lama ditangani halaman sendiri, bukan menu bawaan WebView.
        web.setHapticFeedbackEnabled(false);
        web.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { return true; } });
        web.addJavascriptInterface(new Bridge(), "Layar");
        root = new FrameLayout(this);
        root.addView(web);
        setContentView(root);
        try {
            String html = new String(asset("app.html"), "UTF-8").replace("__KEY__", key);
            web.loadDataWithBaseURL(ORIGIN + "/", html, "text/html", "UTF-8", null);
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    private final android.os.Handler utas = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable aman;

    private static String hari() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

    /** 0 ringan, 1 seimbang, 2 normal. Sisakan ruang untuk RAM yang dipakai sistem. */
    private int kelasRam() {
        android.app.ActivityManager m = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
        android.app.ActivityManager.MemoryInfo i = new android.app.ActivityManager.MemoryInfo();
        m.getMemoryInfo(i);
        long mib = i.totalMem / (1024 * 1024);
        if (m.isLowRamDevice() || mib < 1600) return 0;
        return mib < 2560 ? 1 : 2;
    }

    @SuppressWarnings("deprecation")
    private int kode() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { return 0; } }
    private String namaVersi() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; } }

    /** Mengunduh versi baru. Pemasangannya tetap dikonfirmasi di layar Android. */
    private void unduhBaru() {
        final JSONObject b = status.baru(kode());
        if (b == null) { js("App.unduhan(-1)"); return; }
        if (unduh != null) return;
        final Unduh u = unduh = new Unduh();
        new Thread(new Runnable() { public void run() {
            int hasil = -1;
            try {
                Updates up = new Updates();
                File f = up.berkas();
                if (u.ambil(b.getString("apk"), b.getString("sha256"), f, new Unduh.Lapor() { public void maju(int p) { js("App.unduhan(" + p + ")"); } })
                    && unduh == u) {
                    PackageInfo apk = getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
                    if (apk == null || apk.versionCode <= kode() || !b.getString("nama").equals(apk.versionName)
                            || up.check(f).has("error")) {
                        hasil = -4;
                        f.delete();
                    } else if (unduh == u) { hasil = 101; up.install(f); }
                }
            } catch (Exception e) { /* tampil sebagai gagal */ }
            if (unduh == u) { unduh = null; js("App.unduhan(" + hasil + ")"); }
        }}).start();
    }

    /** Kunci YouTube Data API dipasang saat APK dibuat (assets/kunci-api.txt), bukan disimpan di repositori. */
    private String kunciApi() {
        try { return new String(asset("kunci-api.txt"), "UTF-8").trim(); } catch (IOException e) { return ""; }
    }

    /** Sidik SHA-1 tanda tangan APK, supaya kunci API bisa dibatasi hanya untuk aplikasi ini. */
    @SuppressWarnings("deprecation")
    private String sidik() {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-1").digest(getPackageManager()
                .getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES).signatures[0].toByteArray());
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02X", x & 255));
            return b.toString();
        } catch (Exception e) { return ""; }
    }

    private byte[] asset(String n) throws IOException {
        InputStream in = getAssets().open(n);
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int r;
            while ((r = in.read(b)) > 0) o.write(b, 0, r);
            return o.toByteArray();
        } finally { in.close(); }
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() { public void run() {
            if (web != null && !isDestroyed()) web.evaluateJavascript(code, null);
        } });
    }

    private static String ip() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                if (n.isUp() && !n.isLoopback())
                    for (InetAddress a : Collections.list(n.getInetAddresses()))
                        if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
        } catch (Exception e) { /* tidak ada jaringan */ }
        return null;
    }

    // Hanya utas HTTP yang menunggu. Jangan tahan kunci Bridge saat WebView menjalankan JS.
    private final PhoneServer.Remote remote = new PhoneServer.Remote() {
        public JSONObject run(final PhoneServer source, String action, int value, int video) throws Exception {
            final java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            final String[] result = new String[1];
            final long until = android.os.SystemClock.uptimeMillis() + 1800;
            final String command = "window.App&&App.remote(" + JSONObject.quote(action) + "," + value + "," + video + ")";
            runOnUiThread(new Runnable() { public void run() {
                if (!foreground || source != server || android.os.SystemClock.uptimeMillis() > until) {
                    done.countDown();
                    return;
                }
                if (pusat.media.active()) {
                    try { result[0] = pusat.media.remote(action, value, video).toString(); }
                    catch (Exception e) { result[0] = null; }
                    finally { done.countDown(); }
                    return;
                }
                web.evaluateJavascript(command, new android.webkit.ValueCallback<String>() {
                    public void onReceiveValue(String value) { result[0] = value; done.countDown(); }
                });
            }});
            if (!done.await(2, java.util.concurrent.TimeUnit.SECONDS) || source != server ||
                result[0] == null || !result[0].startsWith("{")) return null;
            return new JSONObject(result[0]);
        }
    };

    private synchronized void stopServer() { if (server != null) { server.stop(); server = null; } }

    class Bridge {
        @JavascriptInterface public String call(String k, String cmd, String a, String b) {
            if (!key.equals(k)) return "";
            try { return run(cmd, a, b); } catch (Exception e) { return "{\"error\":true}"; }
        }
    }

    private synchronized String run(String cmd, String a, String b) throws Exception {
        if (cmd.equals("pusatTV")) {
            final boolean parent = "orangtua".equals(a);
            if (!foreground || !core.setuju() || (!parent && !"anak".equals(a))
                    || (parent && !core.check(b))) return "false";
            runOnUiThread(() -> {
                if (!foreground || isFinishing() || isDestroyed() || pusat.media.active()) return;
                if (parent) pusat.parent(); else pusat.child();
            });
            return "true";
        }
        if (cmd.equals("favorit")) return core.favorit().toString();
        if (cmd.equals("ubahFavorit")) {
            JSONObject v = new JSONObject(b);
            return String.valueOf(core.ubahFavorit(a, v.optString("kanal"), v.optString("title"),
                v.getBoolean("tambah"), v.optString("pin")));
        }
        if (cmd.equals("state")) return new JSONObject().put("profilRam", profilRam).put("performa", core.opt("performa"))
                .put("modeFav", core.opt("modeFav")).put("pinFav", core.opt("pinFav")).put("ulangFav", core.opt("ulangFav")).put("items", core.items()).put("blokir", core.idBlokir()).put("left", core.left()).put("total", core.total()).put("limit", core.limitMin()).put("bed", core.bed()).put("anim", core.anim()).put("cc", core.opt("cc")).put("vol", core.opt("vol")).put("tema", core.opt("tema")).put("hasPin", core.hasPin()).put("setuju", core.setuju()).put("sleep", core.sleeping()).put("layanan", status.isi(System.currentTimeMillis(), kode(), hari())).put("ver", new Updates().version() + (pribadi() ? " (pribadi)" : "")).toString();
        if (cmd.equals("tick")) { long l = core.tick(Integer.parseInt(a)); return core.sleeping() ? "0" : String.valueOf(l); }
        if (cmd.equals("limit")) { core.setLimit(Integer.parseInt(a)); return "true"; }
        if (cmd.equals("addTime")) { core.addTime(Integer.parseInt(a)); return "true"; }
        if (cmd.equals("remove")) { core.remove(a); return "true"; }
        if (cmd.equals("setuju")) { core.setujui(); return "true"; }
        if (cmd.equals("carikanal")) {
            final String q = a;
            final boolean luas = b.equals("1");
            pool.execute(new Runnable() { public void run() {
                js("App.temuan(" + JSONObject.quote(q) + "," + JSONObject.quote(feed.cari(q, luas)) + "," + (luas ? 1 : 0) + ")");
            }});
            return "true";
        }
        if (cmd.equals("tambah")) {
            JSONObject o = new JSONObject(b);
            if (!a.matches("UU[\\w-]{22}") || !feed.lolos(a)) return "false";
            String t = o.optString("title").trim();
            boolean ok = core.add("list", a, t.isEmpty() ? "Kanal" : t.length() > 90 ? t.substring(0, 90) : t, "");
            feed.icon(a, o.optString("icon"), System.currentTimeMillis());
            return String.valueOf(ok);
        }
        if (cmd.equals("tampil")) return String.valueOf(core.tampil(a, b.equals("1")));
        if (cmd.equals("blokir")) { JSONObject o = new JSONObject(b); return String.valueOf(core.blokir(a, o.optString("title"), o.optString("kanal"))); }
        if (cmd.equals("buka")) { core.bukaBlokir(a); return "true"; }
        if (cmd.equals("blokiran")) {
            final java.util.List<String> l = core.judulLama();
            if (!l.isEmpty()) pool.execute(new Runnable() { public void run() {
                try { core.judulBaru(l, feed.judul(l)); js("App.blokiran()"); } catch (Exception e) { /* coba lagi nanti */ }
            }});
            return core.blokiran().toString();
        }
        if (cmd.equals("bed")) { core.setBed(Integer.parseInt(a)); return "true"; }
        if (cmd.equals("mark")) { int i = b.indexOf(' '); core.mark(a, b.substring(0, i), Integer.parseInt(b.substring(i + 1))); return "true"; }
        if (cmd.equals("last")) return core.last(a);
        if (cmd.equals("anim")) { core.setAnim(a.equals("1")); return "true"; }
        if (cmd.equals("check")) return new JSONObject().put("ok", core.check(a)).put("wait", core.lockedFor()).toString();
        if (cmd.equals("setPin")) return String.valueOf(core.setPin(a, b));
        if (cmd.equals("teks")) return status.teks(a, System.currentTimeMillis());
        if (cmd.equals("cek")) {
            if ("1".equals(a)) status.minta();
            pool.execute(new Runnable() { public void run() {
                long t = System.currentTimeMillis();
                status.cek(t);
                feed.atur(kanal, status.luas(), status.batasLuas());
                js("App.layanan()");
                if (!pribadi()) hadir.lapor(hari(), t);
                kanal.segarkan(t, status);
            }});
            return "true";
        }
        if (cmd.equals("baca")) { status.baca(a, hari()); return "true"; }
        if (cmd.equals("nanti")) { status.nanti(Integer.parseInt(a), System.currentTimeMillis()); return "true"; }
        if (cmd.equals("unduh")) { unduhBaru(); return "true"; }
        if (cmd.equals("unduhBatal")) { Unduh u = unduh; unduh = null; if (u != null) u.batalkan(); return "true"; }
        if (cmd.equals("opt")) { core.setOpt(a, Integer.parseInt(b)); return "true"; }
        if (cmd.equals("icon")) {
            final String id = a;
            String c = feed.cachedIcon(id, System.currentTimeMillis());
            if (c != null) return c;
            pool.execute(new Runnable() { public void run() {
                js("App.icon(" + JSONObject.quote(id) + "," + JSONObject.quote(feed.loadIcon(id, core.ids(), System.currentTimeMillis())) + ")");
            }});
            return "";
        }
        if (cmd.equals("gabung")) {
            final String ticket = a;
            JSONObject source = new JSONObject(b);
            final String id = source.getString("id"), next = source.optString("next");
            pool.execute(new Runnable() { public void run() {
                String r = feed.page(id, next);
                js("App.gabung(" + JSONObject.quote(ticket) + "," + JSONObject.quote(r) + ")");
            }});
            return "true";
        }
        if (cmd.equals("more")) {
            final String id = a, next = b;
            pool.execute(new Runnable() { public void run() {
                js("App.more(" + JSONObject.quote(id) + "," + JSONObject.quote(feed.page(id, next)) + ")");
            }});
            return "true";
        }
        if (cmd.equals("feed")) {
            final String id = a;
            String c = feed.cached(id, System.currentTimeMillis());
            if (c != null) return c;
            pool.execute(new Runnable() { public void run() {
                String r = feed.page(id, "");
                js("App.feed(" + JSONObject.quote(id) + "," + JSONObject.quote(r) + ")");
            }});
            return "";
        }
        if (cmd.equals("phoneOn")) {
            String ip = ip();
            if (!foreground || ip == null) return "";
            if (server == null) server = new PhoneServer(core, asset("hp.html"), new PhoneServer.YouTubeTitles(feed),
                paired -> js("App.refresh(" + paired + ")"), new Updates(), remote);
            return "http://" + ip + ":" + server.start() + "/#" + server.pair();
        }
        if (cmd.equals("phoneEndPairing")) { if (server != null && !server.endPairing()) stopServer(); return "true"; }
        if (cmd.equals("phoneOff")) { stopServer(); return "true"; }
        if (cmd.equals("exit")) {
            runOnUiThread(new Runnable() { public void run() { finish(); } });
            return "true";
        }
        return "";
    }

    /** Update dari HP. Pemasangannya tetap dikonfirmasi di layar Android. */
    class Updates implements PhoneServer.Updater {
        @SuppressWarnings("deprecation") private static final int SIG = PackageManager.GET_SIGNATURES;

        public File target() {
            js("App.status('Menerima file dari HP...')");
            return berkas();
        }

        File berkas() {
            // Android 6 ke bawah hanya bisa memasang dari alamat file biasa.
            File ext = Build.VERSION.SDK_INT < 24 ? getExternalCacheDir() : null;
            return ext != null ? new File(ext, "update.apk") : ApkProvider.file(MainActivity.this);
        }

        public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }

        @SuppressWarnings("deprecation")
        public JSONObject check(File f) throws Exception {
            PackageManager m = getPackageManager();
            PackageInfo me = m.getPackageInfo(getPackageName(), SIG), p = m.getPackageArchiveInfo(f.getPath(), SIG);
            String no = null;
            if (p == null || !getPackageName().equals(p.packageName)) no = "File ini bukan APK KanalKu.";
            else if (p.signatures == null || p.signatures.length == 0 || !java.util.Arrays.equals(p.signatures, me.signatures)) no = "APK ini bukan buatan yang sama, jadi ditolak.";
            else if (p.versionCode < me.versionCode) no = "Versi " + p.versionName + " lebih lama dari yang ada di TV.";
            js("App.status(" + JSONObject.quote(no == null ? "Versi " + p.versionName + " diterima. Membuka pemasang..." : no) + ")");
            return no == null ? new JSONObject().put("ver", p.versionName) : new JSONObject().put("error", no);
        }

        public void install(final File f) {
            web.postDelayed(new Runnable() { public void run() {
                Intent i = new Intent(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                f.setReadable(true, false);
                i.setDataAndType(Build.VERSION.SDK_INT >= 24 ? ApkProvider.uri(MainActivity.this) : Uri.fromFile(f), "application/vnd.android.package-archive");
                try { startActivity(i); } catch (RuntimeException e) { js("App.status('Pemasang Android tidak bisa dibuka di perangkat ini.')"); }
            }}, 1500);
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode();
        String k = null;
        if (c == KeyEvent.KEYCODE_DPAD_UP) k = "up";
        else if (c == KeyEvent.KEYCODE_DPAD_DOWN) k = "down";
        else if (c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_MEDIA_REWIND) k = "left";
        else if (c == KeyEvent.KEYCODE_DPAD_RIGHT || c == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) k = "right";
        else if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER
              || c == KeyEvent.KEYCODE_NUMPAD_ENTER || c == KeyEvent.KEYCODE_BUTTON_A) k = "ok";
        else if (c == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || c == KeyEvent.KEYCODE_MEDIA_PLAY
              || c == KeyEvent.KEYCODE_MEDIA_PAUSE) k = "play";
        else if (c == KeyEvent.KEYCODE_BACK || c == KeyEvent.KEYCODE_ESCAPE || c == KeyEvent.KEYCODE_BUTTON_B) k = "back";
        else if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) k = String.valueOf(c - KeyEvent.KEYCODE_0);
        if (k == null || web == null) return super.dispatchKeyEvent(e);
        boolean arrow = k.equals("up") || k.equals("down") || k.equals("left") || k.equals("right");
        // Tombol OK dibedakan antara tekan biasa dan tekan lama.
        if (k.equals("ok")) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) web.evaluateJavascript("window.App&&App.tekan()", null);
            else if (e.getAction() == KeyEvent.ACTION_UP) web.evaluateJavascript("window.App&&App.lepas()", null);
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && (arrow || e.getRepeatCount() == 0))
            web.evaluateJavascript("window.App&&App.key('" + k + "')", null);
        return true;
    }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private final Runnable pickerTimeout = () -> {
        if (!foreground) stopServer();
    };
    private synchronized void pauseRemote() {
        if (pusat.selecting() && server != null && server.endPairing()) {
            // Pemilih dokumen membuka aktivitas Android. Tolak perintah hingga TV kembali.
            server.suspendForPicker(true);
            utas.postDelayed(pickerTimeout, 120000);
        } else stopServer();
    }
    private synchronized void resumeRemote() {
        utas.removeCallbacks(pickerTimeout);
        if (server != null) server.suspendForPicker(false);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (pusat != null) pusat.picked(request, result, data);
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            pusat.abandonPicker();
            pusat.close();
            if (web != null) js("if(window.App){App.pause();App.start()}");
        }
    }

    // Keluar lewat tombol Home: video berhenti, dan area orang tua tertutup lagi.
    @Override protected void onStop() {
        foreground = false;
        pusat.close();
        super.onStop();
        if (web == null) return;
        web.evaluateJavascript("window.App&&App.pause()", null);
        pauseRemote();
        web.onPause();
        aman.run();
    }
    // RAM hampir habis: pemutar yang sedang tidak dipakai dibuang dulu.
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (web != null && (level == TRIM_MEMORY_RUNNING_CRITICAL || level >= TRIM_MEMORY_BACKGROUND)) js("window.App&&App.hemat()");
    }
    @Override protected void onStart() {
        super.onStart();
        foreground = true;
        resumeRemote();
        if (web == null) return;
        web.onResume();
        web.evaluateJavascript("window.App&&App.cek()", null);
    }
    @Override protected void onDestroy() { utas.removeCallbacksAndMessages(null); pool.shutdownNow(); stopServer(); if (web != null) web.destroy(); super.onDestroy(); }
}
