package com.layaranak.tv;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Penghitung perangkat aktif. Sekali sehari aplikasi mengambil satu berkas kecil dari GitHub, dan GitHub menghitung
 * berapa kali berkas itu diambil. Tidak ada ID perangkat, nama, atau tontonan yang dikirim.
 */
public class Hadir {
    static final String ALAMAT = "https://github.com/triresal/kanalku-status/releases/download/hitung/";
    private final Core.Store s;
    private final String versi;

    public Hadir(Core.Store s, String versi) { this.s = s; this.versi = versi; }

    /** Gagal berarti dicoba lagi paling cepat satu jam kemudian. Tidak pernah memengaruhi tontonan. */
    public synchronized void lapor(String hari, long now) {
        if (hari.equals(s.get("hadir")) && versi.equals(s.get("pasang"))) return;
        String c = s.get("hadirCoba");
        if (c != null && now - Long.parseLong(c) < 3600000L && now >= Long.parseLong(c)) return;
        s.put("hadirCoba", String.valueOf(now));
        try {
            if (!hari.equals(s.get("hadir")) && ambil(ALAMAT + "hadir-" + versi + ".txt")) s.put("hadir", hari);
            if (!versi.equals(s.get("pasang")) && ambil(ALAMAT + "pasang-" + versi + ".txt")) s.put("pasang", versi);
        } catch (IOException e) { /* dicoba lagi nanti */ }
    }

    /** Pengalihannya tidak perlu diikuti: hitungan sudah bertambah saat berkas diminta. */
    protected boolean ambil(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "KanalKu");
            int k = c.getResponseCode();
            return k == 200 || k == 302;
        } finally { c.disconnect(); }
    }
}
