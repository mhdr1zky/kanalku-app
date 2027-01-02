package com.layaranak.tv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;

/** Halaman "atur lewat HP". Pasangkan di layar orang tua, lalu gunakan selama KanalKu di depan. */
public class PhoneServer {
    public interface Titles { JSONObject lookup(String type, String id) throws IOException; JSONObject channel(String url) throws Exception;
        /** Ikon kanal yang tampil di TV. fresh = ikon yang baru didapat, atau kosong. */
        String icon(String id, String fresh);
        /** true bila tontonan ini belum ditandai untuk anak oleh YouTube. */
        boolean perluDicek(String type, String id); }

    /** Update aplikasi: folder penampung, pemeriksaan APK, dan pemasangan. */
    public interface Updater { java.io.File target(); JSONObject check(java.io.File apk) throws Exception; void install(java.io.File apk); String version(); }

    public interface Remote {
        JSONObject run(PhoneServer source, String action, int value, int video) throws Exception;
    }

    private final Remote remote;
    private final SecureRandom random = new SecureRandom();
    private String code;
    private int attempts;
    private boolean paired;
    private volatile boolean stopped;
    private volatile boolean suspended;
    void suspendForPicker(boolean suspend) { suspended = suspend; }
    // Tidak ada antrean perintah lama. Utas menganggur dilepas setelah 20 detik.
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(0, 3, 20, TimeUnit.SECONDS,
        new SynchronousQueue<Runnable>());
    private final Core core;
    private final byte[] page;
    private final Titles titles;
    public interface Listener { void changed(boolean paired); }
    private final Listener listener;
    private final Updater updater;
    private static final int MAX_APK = 80000000;
    private final String token;
    private ServerSocket ss;

    public PhoneServer(Core core, byte[] page, Titles titles, Listener listener, Updater updater, Remote remote) {
        this.remote = remote;
        this.core = core; this.page = page; this.titles = titles; this.listener = listener; this.updater = updater;
        byte[] b = new byte[16];
        random.nextBytes(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x & 255));
        token = sb.toString();
    }

    public synchronized String pair() {
        attempts = 5;
        return code = String.valueOf(100000 + random.nextInt(900000));
    }

    public synchronized boolean endPairing() { code = null; return paired; }

    private synchronized boolean login(String key, String input) {
        if (stopped) return false;
        if (token.equals(key)) return true;
        if (code == null || input == null || input.isEmpty() || attempts <= 0) return false;
        attempts--;
        if (!code.equals(input)) return false;
        paired = true;
        endPairing();
        listener.changed(true);
        return true;
    }

    public synchronized int start() throws IOException {
        if (stopped) throw new IOException("Sesi selesai");
        if (ss != null) return ss.getLocalPort();
        ServerSocket t;
        try { t = new ServerSocket(8090); } catch (IOException e) { t = new ServerSocket(0); }
        ss = t;
        final ServerSocket me = t;
        Thread th = new Thread(new Runnable() { public void run() {
            while (!me.isClosed()) {
                try {
                    final Socket k = me.accept();
                    k.setSoTimeout(8000);
                    try { workers.execute(new Runnable() { public void run() {
                        try { serve(k); } catch (Exception e) { /* koneksi putus */ }
                        finally { try { k.close(); } catch (IOException e) { /* abaikan */ } }
                    }}); } catch (RejectedExecutionException busy) { k.close(); }
                } catch (IOException e) { /* ditutup */ }
            }
        }});
        th.setDaemon(true);
        th.start();
        return t.getLocalPort();
    }

    public synchronized void stop() {
        stopped = true;
        endPairing();
        workers.shutdownNow();
        if (ss != null) try { ss.close(); } catch (IOException e) { /* abaikan */ }
        ss = null;
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1 && c != '\n') {
            if (c != '\r') sb.append((char) c);
            if (sb.length() > 8192) throw new IOException("baris terlalu panjang");
        }
        return sb.toString();
    }

    private void serve(Socket k) throws Exception {
        InputStream in = k.getInputStream();
        String[] req = line(in).split(" ");
        if (req.length < 2) return;
        int len = 0, n = 0;
        boolean ours = false;
        String h, tok = "";
        while (!(h = line(in)).isEmpty()) {
            if (++n > 100) return;
            String l = h.toLowerCase();
            if (l.startsWith("content-length:")) len = Integer.parseInt(l.substring(15).trim());
            if (l.startsWith("x-layar-anak:")) ours = true;
            if (l.startsWith("x-token:")) tok = l.substring(8).trim();
        }
        if (stopped) return;
        if (suspended) {
            json(k, 503, new JSONObject().put("error","TV sedang memilih berkas."));
            return;
        }
        if (req[0].equals("GET") && req[1].equals("/")) { send(k, 200, "text/html", page); return; }
        if (req[0].equals("POST") && req[1].equals("/update") && ours) { update(k, in, len, tok); return; }
        // Tajuk khusus mencegah situs lain di peramban HP mengirim perintah ke TV.
        if (!req[0].equals("POST") || !ours || len < 0 || len > 8192) { json(k, 404, new JSONObject()); return; }
        byte[] b = new byte[len];
        for (int off = 0; off < len; ) {
            int r = in.read(b, off, len - off);
            if (r < 0) return;
            off += r;
        }
        Map<String, String> f = new HashMap<String, String>();
        for (String p : new String(b, "UTF-8").split("&")) {
            int i = p.indexOf('=');
            if (i > 0) f.put(p.substring(0, i), URLDecoder.decode(p.substring(i + 1), "UTF-8"));
        }
        JSONObject o = new JSONObject();
        boolean enter = req[1].equals("/masuk");
        if (!login(f.get("token"), enter ? f.get("kode") : null)) {
            json(k, 403, o.put("error", "Buka Lewat HP di TV dan gunakan kode baru.").put("login", true));
            return;
        }
        if (enter) { json(k, 200, state(o.put("token", token))); return; }
        if (req[1].equals("/remote")) {
            String action = f.get("aksi");
            if (action == null || !action.matches("status|play|pause|prev|next|seek|volume|stop|pick")) {
                json(k, 400, o.put("error", "Perintah tidak dikenal.")); return;
            }
            int value = 0, video = 0;
            try {
                if (!"status".equals(action)) video = Integer.parseInt(f.get("video"));
                if ("seek".equals(action) || "volume".equals(action) || "pick".equals(action))
                    value = Integer.parseInt(f.get("nilai"));
            } catch (NumberFormatException e) { value = -1; }
            if (value < 0 || video < 0 || ("volume".equals(action) && value > 100)) {
                json(k, 400, o.put("error", "Nilai tidak sesuai.")); return;
            }
            JSONObject result = remote.run(this, action, value, video);
            if (result == null) json(k, 503, o.put("error", "TV sedang sibuk. Coba lagi."));
            else json(k, 200, result.put("tema", core.opt("tema")));
            return;
        }
        if (req[1].equals("/tambah")) { add(k, f, o); return; }
        if (req[1].equals("/hapus")) { core.remove(f.get("id")); listener.changed(false); json(k, 200, state(o)); return; }
        json(k, 404, o);
    }

    private void add(Socket k, Map<String, String> f, JSONObject o) throws Exception {
        JSONObject p = Core.parse(f.get("url")), t = null;
        String title = f.get("title") == null ? "" : f.get("title").trim(), thumb = "";
        String page = Core.channelPage(f.get("url"));
        if (page != null && page.contains("/c/")) {
            json(k, 400, o.put("error", "Tautan lama ini tidak didukung. Buka kanalnya di YouTube, lalu salin tautan yang ada tanda @."));
            return;
        }
        if (page != null) {
            try { t = titles.channel(page); } catch (Exception e) { /* tanpa judul otomatis */ }
            if (p == null && t != null && t.optString("id").startsWith("UC"))
                p = new JSONObject().put("type", "list").put("id", "UU" + t.getString("id").substring(2));
            if (p == null) {
                json(k, 400, o.put("error", "Kanal ini belum bisa dibuka. Periksa tautan dan internet TV, lalu coba lagi."));
                return;
            }
        }
        if (p == null) {
            json(k, 400, o.put("error", f.get("url") != null && f.get("url").contains("/shorts/") ? "Video Shorts tidak dipakai di KanalKu. Pilih video biasa atau kanalnya."
                : "Tautan ini belum bisa dipakai. Salin tautan kanal, playlist, atau video YouTube."));
            return;
        }
        if (page == null) try {
            t = titles.lookup(p.getString("type"), p.getString("id"));
            if (t == null) {
                json(k, 400, o.put("error", "YouTube tidak mengizinkan tontonan ini diputar di aplikasi lain. Coba yang lain."));
                return;
            }
            thumb = t.optString("thumbnail_url");
            if (!thumb.startsWith("https://")) thumb = "";
        } catch (IOException e) { /* tanpa judul otomatis */ }
        if (title.isEmpty() && t != null) title = t.optString("title");
        if (title.isEmpty()) title = page != null ? "Kanal" : p.getString("type").equals("list") ? "Playlist" : "Video";
        if (title.length() > 90) title = title.substring(0, 90);
        if (stopped) return;
        if (!core.add(p.getString("type"), p.getString("id"), title, thumb)) {
            json(k, 400, o.put("error", "Tontonan ini sudah ada di daftar."));
            return;
        }
        if (page != null && t != null) titles.icon(p.getString("id"), t.optString("icon"));
        listener.changed(false);
        o.put("cek", titles.perluDicek(p.getString("type"), p.getString("id")));
        json(k, 200, state(o));
    }

    private JSONObject state(JSONObject o) throws Exception {
        org.json.JSONArray semua = core.items(), a = new org.json.JSONArray();
        for (int i = 0; i < semua.length(); i++) {
            JSONObject x = semua.getJSONObject(i);
            if (x.optBoolean("sembunyi")) continue;
            a.put(x);
            String id = x.getString("id"), u = x.optString("thumb");
            if (x.getString("type").equals("video")) u = "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
            x.put("icon", u.isEmpty() ? titles.icon(id, "") : u);
        }
        return o.put("items", a).put("ver", updater.version()).put("tema", core.opt("tema"));
    }

    /** Menerima APK dari HP. Hanya KanalKu yang tidak lebih lama dari versi terpasang yang diteruskan ke Android. */
    private void update(Socket k, InputStream in, int len, String tok) throws Exception {
        JSONObject o = new JSONObject();
        if (!token.equals(tok)) { json(k, 403, o.put("error", "Muat ulang halaman ini.")); return; }
        if (len <= 0 || len > MAX_APK) { json(k, 400, o.put("error", "File ini bukan APK KanalKu.")); return; }
        final java.io.File f = updater.target();
        OutputStream out = new java.io.FileOutputStream(f);
        int left = len;
        try {
            byte[] b = new byte[32768];
            for (int r; left > 0 && (r = in.read(b, 0, Math.min(b.length, left))) > 0; left -= r) out.write(b, 0, r);
        } finally { out.close(); }
        if (stopped || left > 0) { f.delete(); return; }
        o = updater.check(f);
        if (o.has("error")) { f.delete(); json(k, 400, o); return; }
        json(k, 200, o);
        if (!stopped) updater.install(f);
    }

    private static void json(Socket k, int code, JSONObject o) throws IOException {
        send(k, code, "application/json", o.toString().getBytes("UTF-8"));
    }

    private static void send(Socket k, int code, String type, byte[] body) throws IOException {
        OutputStream out = k.getOutputStream();
        out.write(("HTTP/1.1 " + code + " X\r\nContent-Type: " + type + "; charset=utf-8\r\nContent-Length: "
            + body.length + "\r\nCache-Control: no-store\r\nX-Frame-Options: DENY\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }

    /** Judul dan gambar dari oEmbed resmi YouTube. null = tidak boleh disematkan / tidak ada. */
    public static class YouTubeTitles implements Titles {
        private final Feed feed;
        public YouTubeTitles(Feed feed) { this.feed = feed; }
        public JSONObject channel(String url) throws Exception { return feed.channel(url); }
        public boolean perluDicek(String type, String id) { return feed.perluDicek(type, id); }
        public String icon(String id, String fresh) { return feed.icon(id, fresh, System.currentTimeMillis()); }
        public JSONObject lookup(String type, String id) throws IOException {
            String u = "https://www.youtube.com/" + (type.equals("list") ? "playlist?list=" : "watch?v=") + id;
            HttpURLConnection c = (HttpURLConnection) new URL("https://www.youtube.com/oembed?format=json&url="
                + URLEncoder.encode(u, "UTF-8")).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            try {
                int r = c.getResponseCode();
                if (r == 400 || r == 401 || r == 403 || r == 404) return type.equals("list") ? new JSONObject() : null;
                if (r != 200) throw new IOException("HTTP " + r);
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[4096];
                int n;
                InputStream in = c.getInputStream();
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
                return new JSONObject(o.toString("UTF-8"));
            } catch (org.json.JSONException e) { throw new IOException(e); }
            finally { c.disconnect(); }
        }
    }
}
