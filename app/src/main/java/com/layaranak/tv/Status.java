package com.layaranak.tv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Sakelar jarak jauh. Pemilik aplikasi bisa menghentikan KanalKu di semua perangkat lewat satu file teks publik:
 * baris pertama "aktif" atau "berhenti", baris kedua pesan untuk layar. Tidak ada data perangkat yang dikirim.
 */
public class Status {
    /** Dua jalur ke file yang sama, untuk berjaga bila salah satunya diblokir penyedia internet. */
    static final String[] SUMBER = {
        "https://raw.githubusercontent.com/triresal/kanalku-status/main/status.txt",
        "https://api.github.com/repos/triresal/kanalku-status/contents/status.txt"};
    /** File yang tidak terbaca padahal internet jalan masih ditoleransi selama ini. */
    static final long TOLERANSI = 24 * 3600000L;

    private final Core.Store s;
    private volatile boolean gagal;

    /** Salinan pribadi pembuat (assets/pribadi.txt ada di APK) tidak mengikuti sakelar. APK di GitHub tidak pernah memuatnya. */
    private final boolean pribadi;

    public Status(Core.Store s) { this(s, false); }
    public Status(Core.Store s, boolean pribadi) { this.s = s; this.pribadi = pribadi; }

    private long num(String k) { try { return Long.parseLong(s.get(k)); } catch (NumberFormatException e) { return 0; } }

    /** {status, pesan}, atau null bila isinya bukan status yang dikenal. */
    public static String[] urai(String t) {
        if (t == null) return null;
        String[] b = t.replace("\uFEFF", "").trim().split("\\r?\\n", 2);
        String k = b[0].trim().toLowerCase(java.util.Locale.US);
        if (!k.equals("aktif") && !k.equals("berhenti")) return null;
        String p = b.length > 1 ? b[1].trim().replaceAll("\\s+", " ") : "";
        return new String[]{k, p.length() > 140 ? p.substring(0, 140) : p};
    }

    /** Perangkat pembuat yang sudah dikecualikan sejak sebelum versi publik. Tidak ada cara menambah perangkat lain. */
    private boolean pemilik() { return pribadi || "1".equals(s.get("pemilik")); }

    public synchronized boolean berhenti(long now) {
        if (pemilik()) return false;
        if ("berhenti".equals(s.get("stIsi"))) return true;
        long sejak = num("stGagal");
        return sejak > 0 && num("stKali") >= 6 && now - sejak >= TOLERANSI;
    }

    public synchronized String pesan() { String p = s.get("stPesan"); return "berhenti".equals(s.get("stIsi")) && p != null ? p : ""; }

    private void simpan(String[] r, long now) {
        s.put("stIsi", r[0]);
        s.put("stPesan", r[1]);
        s.put("stGagal", "0");
        s.put("stKali", "0");
        s.put("stKapan", String.valueOf(now));
        gagal = false;
    }

    /** Isi file yang dibaca lewat WebView, dipakai bila jalur biasa gagal. */
    public synchronized String teks(String t, long now) {
        String[] r = urai(t);
        if (r == null) return "";
        simpan(r, now);
        return "ok";
    }

    /** Membaca status terbaru, lalu menyimpannya. Tanpa internet, keadaan terakhir tetap berlaku. */
    public void cek(long now) {
        String[] r = null;
        for (int i = 0; i < SUMBER.length && r == null; i++)
            try { r = urai(ambil(SUMBER[i])); } catch (IOException e) { /* coba jalur berikutnya */ }
        boolean net = r != null || internet();
        synchronized (this) {
            gagal = r == null;
            if (r != null) simpan(r, now);
            else if (net) {
                if (num("stGagal") <= 0 || num("stGagal") > now) s.put("stGagal", String.valueOf(now));
                s.put("stKali", String.valueOf(num("stKali") + 1));
            }
        }
    }

    public JSONObject isi(long now) throws JSONException {
        return new JSONObject().put("stop", berhenti(now)).put("pesan", pesan())
            .put("gagal", gagal).put("isi", s.get("stIsi") == null ? "" : s.get("stIsi")).put("kapan", num("stKapan"))
            .put("sumber", new org.json.JSONArray(java.util.Arrays.asList(SUMBER)));
    }

    protected String ambil(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u + "?t=" + System.currentTimeMillis() / 60000).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "KanalKu");
            c.setRequestProperty("Accept", "application/vnd.github.raw, text/plain");
            if (c.getResponseCode() != 200) throw new IOException("kode " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[1024];
            int n;
            while (o.size() < 4096 && (n = in.read(b)) > 0) o.write(b, 0, n);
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
