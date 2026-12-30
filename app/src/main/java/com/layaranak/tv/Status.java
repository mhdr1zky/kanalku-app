package com.layaranak.tv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Kabar dari pembuat KanalKu, dibaca dari satu berkas publik: aplikasi aktif atau berhenti, versi terbaru,
 * versi minimal, pesan untuk orang tua, dan batas pencarian. Tidak ada data perangkat yang dikirim.
 * Versi 1.0 membaca status.txt, jadi keduanya bisa dihentikan sendiri-sendiri.
 */
public class Status {
    /** Dua jalur ke berkas yang sama, untuk berjaga bila salah satunya diblokir penyedia internet. */
    static final String[] SUMBER = {
        "https://raw.githubusercontent.com/triresal/kanalku-status/main/kabar.json",
        "https://api.github.com/repos/triresal/kanalku-status/contents/kabar.json"};
    static final Pattern APK = Pattern.compile("https://github\\.com/(?:triresal|mhdr1zky)/kanalku-app/releases/download/v[\\w.]{1,12}/KanalKu-[\\w.]{1,12}\\.apk");
    /** Berkas yang tidak terbaca padahal internet jalan masih ditoleransi selama ini. */
    static final long TOLERANSI = 24 * 3600000L;
    static final long NANTI = 3 * 86400000L;

    // Kanal rilis fork terpisah dari kabar dan status layanan pembuat.
    static final String LATEST = "https://api.github.com/repos/mhdr1zky/kanalku-app/releases/latest";
    private final String terpasang;
    private JSONObject rilis;
    private boolean gagalRilis;
    private long cobaRilis;
    private volatile boolean paksa;

    // Urutan numerik tag stabil vX.Y atau vX.Y.Z, bukan versionCode Android.
    static int urutan(String nama) {
        if (nama == null || !nama.matches("[0-9]{1,3}\\.[0-9]{1,3}(\\.[0-9]{1,3})?")) return -1;
        String[] angka = nama.split("\\.");
        return Integer.parseInt(angka[0]) * 1000000 + Integer.parseInt(angka[1]) * 1000
            + (angka.length == 3 ? Integer.parseInt(angka[2]) : 0);
    }

    static JSONObject bacaRilis(String teks) throws JSONException {
        JSONObject o = new JSONObject(teks);
        String tag = o.getString("tag_name");
        if (o.optBoolean("draft", true) || o.optBoolean("prerelease", true) || !tag.startsWith("v")) return null;
        String nama = tag.substring(1);
        int urut = urutan(nama);
        if (urut < 0) return null;
        String file = "KanalKu-" + nama + ".apk";
        String url = "https://github.com/mhdr1zky/kanalku-app/releases/download/" + tag + "/" + file;
        JSONArray aset = o.getJSONArray("assets");
        for (int i = 0; i < aset.length(); i++) {
            JSONObject a = aset.getJSONObject(i);
            String digest = a.optString("digest");
            if (file.equals(a.optString("name")) && url.equals(a.optString("browser_download_url"))
                    && "uploaded".equals(a.optString("state")) && digest.matches("sha256:[0-9a-f]{64}")) {
                return new JSONObject().put("nama", nama).put("kode", urut).put("apk", url)
                    .put("sha256", digest.substring(7)).put("isi", new JSONArray().put("Rilis GitHub mhdr1zky/kanalku-app"));
            }
        }
        return null;
    }

    private void cekRilis(long now) {
        if (terpasang == null || pribadi) return;
        synchronized (this) {
            if (!paksa && cobaRilis > 0 && now >= cobaRilis && now - cobaRilis < (gagalRilis ? 900000L : 21600000L)) return;
            paksa = false;
            cobaRilis = now;
        }
        JSONObject hasil = null;
        try { hasil = bacaRilis(ambil(LATEST)); } catch (IOException | JSONException e) { /* coba lagi nanti */ }
        synchronized (this) {
            gagalRilis = hasil == null;
            rilis = hasil;
        }
    }

    private final Core.Store s;
    private volatile boolean gagal;
    private JSONObject kabar;

    /** Salinan pribadi pembuat (assets/pribadi.txt ada di APK) tidak mengikuti sakelar. APK di GitHub tidak pernah memuatnya. */
    private final boolean pribadi;

    public Status(Core.Store s) { this(s, false); }
    public Status(Core.Store s, boolean pribadi) {
        this(s, pribadi, null);
    }
    public Status(Core.Store s, boolean pribadi, String terpasang) {
        this.terpasang = terpasang;
        this.s = s; this.pribadi = pribadi;
        kabar = urai(s.get("kbIsi"));
        if (kabar == null) kabar = new JSONObject();
    }

    private long num(String k) { try { return Long.parseLong(s.get(k)); } catch (NumberFormatException e) { return 0; } }

    /** Isi berkas, atau null bila bukan kabar yang dikenal. */
    public static JSONObject urai(String t) {
        if (t == null || t.length() > 30000) return null;
        try {
            JSONObject o = new JSONObject(t.replace("\uFEFF", "").trim());
            String k = o.optString("status");
            return k.equals("aktif") || k.equals("berhenti") ? o : null;
        } catch (JSONException e) { return null; }
    }

    private static String potong(String t, int n) {
        t = t.trim().replaceAll("\\s+", " ");
        return t.length() > n ? t.substring(0, n) : t;
    }

    /** Perangkat pembuat yang sudah dikecualikan sejak sebelum versi publik. Tidak ada cara menambah perangkat lain. */
    private boolean pemilik() { return pribadi || "1".equals(s.get("pemilik")); }

    private boolean dihentikan() { return "berhenti".equals(kabar.optString("status")); }

    public synchronized boolean berhenti(long now) {
        if (pemilik()) return false;
        if (dihentikan()) return true;
        long sejak = num("kbGagal");
        return sejak > 0 && num("kbKali") >= 6 && now - sejak >= TOLERANSI;
    }

    public synchronized String pesan() { return dihentikan() ? potong(kabar.optString("pesan"), 140) : ""; }

    private void simpan(String t, JSONObject o, long now) {
        kabar = o;
        s.put("kbIsi", t);
        s.put("kbGagal", "0");
        s.put("kbKali", "0");
        s.put("kbKapan", String.valueOf(now));
        gagal = false;
    }

    /** Isi berkas yang dibaca lewat WebView, dipakai bila jalur biasa gagal. */
    public synchronized String teks(String t, long now) {
        JSONObject o = urai(t);
        if (o == null) return "";
        simpan(t, o, now);
        return "ok";
    }

    /** Membaca kabar terbaru, lalu menyimpannya. Tanpa internet, keadaan terakhir tetap berlaku. */
    public void cek(long now) {
        String t = null;
        JSONObject o = null;
        for (int i = 0; i < SUMBER.length && o == null; i++)
            try { t = ambil(SUMBER[i]); o = urai(t); } catch (IOException e) { /* coba jalur berikutnya */ }
        boolean net = o != null || internet();
        cekRilis(now);
        synchronized (this) {
            gagal = o == null;
            if (o != null) simpan(t, o, now);
            else if (net) {
                if (num("kbGagal") <= 0 || num("kbGagal") > now) s.put("kbGagal", String.valueOf(now));
                s.put("kbKali", String.valueOf(num("kbKali") + 1));
            }
        }
    }

    // ---- Versi baru ----
    /** Angka tetap 0-99 per perangkat, supaya versi baru bisa ditawarkan bertahap. Tidak pernah dikirim. */
    private int undian() {
        String v = s.get("undian");
        if (v == null) { v = String.valueOf((int) (Math.random() * 100)); s.put("undian", v); }
        return (int) num("undian");
    }

    /** Orang tua membuka Update: versi baru langsung ditawarkan, tidak menunggu giliran bertahap. */
    private volatile boolean diminta;
    public void minta() { diminta = true; paksa = true; }

    /** Versi yang ditawarkan untuk aplikasi berkode ini, atau null. */
    public synchronized JSONObject baru(int kode) {
        if (terpasang != null) {
            int lokal = urutan(terpasang);
            return !pribadi && rilis != null && lokal >= 0 && rilis.optInt("kode") > lokal ? rilis : null;
        }
        JSONObject t = kabar.optJSONObject("terbaru"), m = kabar.optJSONObject("minimal");
        if (pribadi || t == null || t.optInt("kode") <= kode || !APK.matcher(t.optString("apk")).matches()
            || !t.optString("sha256").matches("[0-9a-f]{64}")) return null;
        boolean tua = m != null && kode < m.optInt("kode");
        int persen = t.optInt("persen", 100);
        return tua || (diminta ? persen > 0 : undian() < persen) ? t : null;
    }

    public synchronized boolean wajib(int kode, String hari) {
        if (terpasang != null) return false;
        JSONObject m = kabar.optJSONObject("minimal");
        return m != null && kode < m.optInt("kode") && hari.compareTo(m.optString("mulai")) >= 0 && !pemilik() && baru(kode) != null;
    }

    public synchronized void nanti(int kode, long now) { s.put("nanti", kode + " " + now); }

    private boolean ditunda(JSONObject b, long now) {
        String[] v = String.valueOf(s.get("nanti")).split(" ");
        return v.length == 2 && v[0].equals(b.optString("kode")) && now - Long.parseLong(v[1]) < NANTI;
    }

    // ---- Pesan untuk orang tua: 8 terakhir yang masih berlaku, 2 per halaman ----
    private boolean dibaca(String id) { return (" " + s.get("kbBaca") + " ").contains(" " + id + " "); }

    public synchronized JSONArray pesanan(String hari) throws JSONException {
        JSONArray a = kabar.optJSONArray("kabar"), r = new JSONArray();
        if (terpasang != null) {
            String id = "versi-" + terpasang.replace('.', '-');
            r.put(new JSONObject().put("id", id).put("judul", "KanalKu " + terpasang + " terpasang")
                .put("isi", "Buka Semua Video untuk menonton lintas kanal. Periksa rilis GitHub di menu Update.")
                .put("tgl", "").put("penting", false).put("baru", !dibaca(id)));
        }
        for (int i = 0; a != null && i < a.length() && r.length() < 8; i++) {
            JSONObject x = a.optJSONObject(i);
            if (x == null || !x.optString("id").matches("[\\w-]{1,24}") || x.optString("judul").trim().isEmpty()) continue;
            if (terpasang != null && x.optString("judul").startsWith("Selamat datang di KanalKu ")) continue;
            if (!x.optString("sampai").isEmpty() && hari.compareTo(x.optString("sampai")) > 0) continue;
            r.put(new JSONObject().put("id", x.getString("id")).put("judul", potong(x.getString("judul"), 40)).put("isi", potong(x.optString("isi"), 160))
                .put("tgl", potong(x.optString("tgl"), 10)).put("penting", "penting".equals(x.optString("jenis"))).put("baru", !dibaca(x.getString("id"))));
        }
        return r;
    }

    /** id kosong = semua yang sedang tampil. */
    public synchronized void baca(String id, String hari) throws JSONException {
        JSONArray a = pesanan(hari);
        String v = s.get("kbBaca") == null ? "" : s.get("kbBaca");
        for (int i = 0; i < a.length(); i++) {
            String x = a.getJSONObject(i).getString("id");
            if ((id.isEmpty() || id.equals(x)) && !dibaca(x)) v = (v + " " + x).trim();
        }
        String[] l = v.split(" ");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, l.length - 40); i < l.length; i++) b.append(b.length() == 0 ? "" : " ").append(l[i]);
        s.put("kbBaca", b.toString());
    }

    // ---- Pencarian luas ----
    public synchronized boolean luas() { JSONObject c = kabar.optJSONObject("cari"); return c == null || c.optBoolean("luas", true); }
    public synchronized int batasLuas() { JSONObject c = kabar.optJSONObject("cari"); return c == null ? 3 : Math.max(0, Math.min(20, c.optInt("batas", 3))); }

    public synchronized JSONObject isi(long now, int kode, String hari) throws JSONException {
        JSONObject o = new JSONObject().put("stop", berhenti(now)).put("pesan", pesan())
            .put("gagal", gagal).put("cekGagal", terpasang == null ? gagal : gagalRilis || rilis == null)
            .put("github", rilis == null ? "" : rilis.optString("nama")).put("isi", kabar.optString("status")).put("kapan", num("kbKapan"))
            .put("sumber", new JSONArray(java.util.Arrays.asList(SUMBER))).put("kabar", pesanan(hari)).put("wajib", wajib(kode, hari))
            .put("threads", kabar.optString("threads").matches("https://www\\.threads\\.(com|net)/@[\\w.]{1,16}") ? kabar.optString("threads") : "");
        JSONObject b = baru(kode), m = terpasang != null ? null : kabar.optJSONObject("minimal");
        if (b != null) {
            JSONArray l = b.optJSONArray("isi"), r = new JSONArray();
            for (int i = 0; l != null && i < l.length() && r.length() < 3; i++) r.put(potong(l.optString(i), 48));
            o.put("baru", new JSONObject().put("kode", b.optInt("kode")).put("nama", potong(b.optString("nama"), 8)).put("isi", r).put("ditunda", ditunda(b, now))
                .put("sebelum", m != null && kode < m.optInt("kode") ? m.optString("mulai") : ""));
        }
        return o;
    }

    protected String ambil(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u + "?t=" + System.currentTimeMillis() / 60000).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "KanalKu");
            c.setRequestProperty("Accept", LATEST.equals(u) ? "application/vnd.github+json" : "application/vnd.github.raw, text/plain");
            if (c.getResponseCode() != 200) throw new IOException("kode " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            int n;
            while (o.size() < 65536 && (n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    protected boolean internet() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL("https://www.youtube.com/generate_204").openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            return c.getResponseCode() == 204;
        } catch (IOException e) { return false; } finally { if (c != null) c.disconnect(); }
    }
}
