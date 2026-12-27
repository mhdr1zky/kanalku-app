package com.layaranak.tv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Daftar video, nama, dan ikon kanal lewat YouTube Data API v3 yang resmi.
    Data dari YouTube disimpan paling lama 30 hari sesuai kebijakannya. */
public class Feed {
    private static final long HARI = 86400000L;
    private static final String KOSONG = "{\"items\":[],\"next\":\"\"}";
    private final Core.Store s;
    private final String kunci, paket, sidik;

    /** kunci = kunci API, paket dan sidik = identitas aplikasi untuk pembatasan kunci. */
    public Feed(Core.Store s, String kunci, String paket, String sidik) {
        this.s = s; this.kunci = kunci; this.paket = paket; this.sidik = sidik;
    }

    private String simpanan(String key, long now, long max) {
        String v = s.get(key);
        if (v == null) return null;
        int i = v.indexOf(' ');
        return now - Long.parseLong(v.substring(0, i)) > max ? null : v.substring(i + 1);
    }

    public String cached(String id, long now) { return simpanan("daftar3:" + id, now, HARI / 2); }

    public String cachedIcon(String id, long now) { return simpanan("icon:" + id, now, 7 * HARI); }

    /** Ikon tersimpan; fresh disimpan bila ada. */
    public String icon(String id, String fresh, long now) {
        if (fresh != null && fresh.startsWith("https://")) { s.put("icon:" + id, now + " " + fresh); return fresh; }
        String v = simpanan("icon:" + id, now, 30 * HARI);
        return v == null ? "" : v;
    }

    private static String text(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0 && o.size() < 6000000) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { in.close(); }
    }

    private static JSONObject page(JSONArray items, String next) throws JSONException {
        return new JSONObject().put("items", items).put("next", next);
    }

    /** Satu permintaan ke API. Dibuat terpisah supaya bisa diuji tanpa internet. */
    protected String api(String q) throws IOException {
        if (kunci.isEmpty()) throw new IOException("APK ini dibuat tanpa kunci API");
        HttpURLConnection c = (HttpURLConnection) new URL("https://www.googleapis.com/youtube/v3/" + q + "&key=" + URLEncoder.encode(kunci, "UTF-8")).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", paket);
        c.setRequestProperty("X-Android-Package", paket);
        c.setRequestProperty("X-Android-Cert", sidik);
        return text(c.getInputStream());
    }

    private static String e(String x) throws IOException { return URLEncoder.encode(x, "UTF-8"); }

    public String load(String id, long now) {
        // UULF = unggahan tanpa Shorts. Satu halaman sudah penuh video biasa, jadi hemat jatah harian.
        String isi = id.startsWith("UU") ? "UULF" + id.substring(2) : id;
        try {
            JSONArray a = new JSONArray();
            JSONObject r = null;
            String next = "";
            // Tanpa daftar UULF, halaman awal bisa berisi Shorts saja, jadi dilanjutkan sampai ada video biasa.
            for (int i = 0; i < 4 && a.length() < 12; i++) {
                try { r = halaman(isi, next); } catch (java.io.FileNotFoundException e) {
                    if (i > 0 || isi.equals(id)) break;
                    r = halaman(isi = id, next);
                } catch (IOException e) { if (i == 0) throw e; break; }
                JSONArray b = r.getJSONArray("items");
                for (int j = 0; j < b.length(); j++) a.put(b.get(j));
                next = r.getString("next").isEmpty() ? "" : token(r.getString("next"));
                if (next.isEmpty()) break;
            }
            JSONObject o = page(a, next.isEmpty() ? "" : penanda(isi, next));
            if (a.length() > 0) s.put("daftar3:" + id, now + " " + o);
            return a.length() > 0 ? o.toString() : lama(id, now);
        } catch (Exception e) { return lama(id, now); }
    }

    private String lama(String id, long now) {
        String v = simpanan("daftar3:" + id, now, 30 * HARI);
        return v == null ? KOSONG : v;
    }

    private static String penanda(String id, String t) { return "api:" + id + ":" + t; }
    private static String token(String next) { return next.substring(next.indexOf(':', 4) + 1); }

    /** Halaman berikutnya. Bila gagal, penandanya dikembalikan supaya bisa dicoba lagi nanti. */
    public String more(String next) {
        try {
            return halaman(next.substring(4, next.indexOf(':', 4)), token(next)).toString();
        } catch (Exception e) { return "{\"items\":[],\"next\":" + JSONObject.quote(next) + ",\"gagal\":true}"; }
    }

    private JSONObject halaman(String id, String t) throws IOException, JSONException {
        JSONObject o = new JSONObject(api("playlistItems?part=snippet&maxResults=50&playlistId=" + e(id) + (t.isEmpty() ? "" : "&pageToken=" + e(t))));
        JSONArray x = o.optJSONArray("items"), out = new JSONArray();
        StringBuilder ids = new StringBuilder();
        for (int i = 0; x != null && i < x.length(); i++) {
            JSONObject n = x.getJSONObject(i).optJSONObject("snippet"), r = n == null ? null : n.optJSONObject("resourceId");
            String v = r == null ? "" : r.optString("videoId");
            if (v.matches("[\\w-]{11}")) ids.append(ids.length() == 0 ? "" : ",").append(v);
        }
        if (ids.length() > 0) {
            // Ukuran pemutar menunjukkan video tegak (Shorts). Yang tidak boleh disematkan juga dibuang.
            JSONArray d = new JSONObject(api("videos?part=snippet,status,player&maxWidth=640&maxHeight=640&id=" + e(ids.toString()))).optJSONArray("items");
            Set<String> seen = new HashSet<String>();
            for (int i = 0; d != null && i < d.length(); i++) {
                JSONObject v = d.getJSONObject(i), n = v.optJSONObject("snippet"), st = v.optJSONObject("status"), p = v.optJSONObject("player");
                String title = n == null ? "" : n.optString("title");
                if (title.isEmpty() || title.toLowerCase().contains("#short") || "upcoming".equals(n.optString("liveBroadcastContent"))) continue;
                if (st != null && (!st.optBoolean("embeddable", true) || "private".equals(st.optString("privacyStatus")))) continue;
                if (p != null && angka(p, "embedHeight") > angka(p, "embedWidth")) continue;
                if (seen.add(v.optString("id"))) out.put(new JSONObject().put("id", v.getString("id")).put("title", title));
            }
        }
        String next = o.optString("nextPageToken");
        return page(out, next.isEmpty() ? "" : penanda(id, next));
    }

    private static int angka(JSONObject o, String k) {
        try { return Integer.parseInt(o.optString(k, "0")); } catch (NumberFormatException e) { return 0; }
    }

    public String loadIcon(String id, long now) {
        try {
            String u = kanal("id=" + e("UC" + id.substring(2))).getString("icon");
            if (!u.isEmpty()) { s.put("icon:" + id, now + " " + u); return u; }
        } catch (Exception e) { /* pakai simpanan lama di bawah */ }
        return icon(id, "", now);
    }

    /** {id:"UC...", title, icon} dari tautan kanal. */
    public JSONObject channel(String url) throws Exception {
        String p = url.substring(url.indexOf(".com/") + 5);
        if (p.startsWith("channel/")) return kanal("id=" + e(p.substring(8)));
        if (p.startsWith("@")) return kanal("forHandle=" + e(URLDecoder.decode(p, "UTF-8")));
        if (p.startsWith("user/")) return kanal("forUsername=" + e(p.substring(5)));
        throw new IOException("Tautan /c/ tidak didukung API");
    }

    private JSONObject kanal(String q) throws IOException, JSONException {
        JSONArray a = new JSONObject(api("channels?part=snippet&" + q)).optJSONArray("items");
        if (a == null || a.length() == 0) throw new IOException("Kanal tidak ditemukan");
        JSONObject n = a.getJSONObject(0).getJSONObject("snippet"), t = n.optJSONObject("thumbnails"), m = t == null ? null : t.optJSONObject("medium");
        if (m == null && t != null) m = t.optJSONObject("default");
        return new JSONObject().put("id", a.getJSONObject(0).getString("id")).put("title", n.optString("title")).put("icon", m == null ? "" : m.optString("url"));
    }
}
