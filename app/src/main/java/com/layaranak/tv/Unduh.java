package com.layaranak.tv;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Mengunduh APK versi baru dari rilis GitHub, lalu mencocokkan sidik SHA-256-nya sebelum dipasang. */
public class Unduh {
    public interface Lapor { void maju(int persen); }
    static final long MAKS = 60L * 1024 * 1024;
    private volatile boolean batal;

    public void batalkan() { batal = true; }

    protected InputStream alir(String url, long[] ukuran) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "KanalKu");
        if (c.getResponseCode() != 200) throw new IOException("kode " + c.getResponseCode());
        ukuran[0] = c.getContentLength();
        return c.getInputStream();
    }

    /** true bila berkas utuh dan cocok; false bila dibatalkan. Berkas yang tidak cocok dihapus. */
    public boolean ambil(String url, String sha256, File f, Lapor l) throws IOException {
        if (!Status.APK.matcher(url).matches() || !sha256.matches("[0-9a-f]{64}")) throw new IOException("alamat");
        long[] n = {0};
        InputStream in = alir(url, n);
        boolean utuh = false;
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            FileOutputStream o = new FileOutputStream(f);
            try {
                byte[] b = new byte[16384];
                long t = 0;
                int r, p = -1;
                while ((r = in.read(b)) > 0) {
                    if (batal) return false;
                    if ((t += r) > MAKS) throw new IOException("terlalu besar");
                    o.write(b, 0, r);
                    d.update(b, 0, r);
                    int q = n[0] > 0 ? (int) Math.min(100, t * 100 / n[0]) : 0;
                    if (q != p) l.maju(p = q);
                }
            } finally { o.close(); }
            StringBuilder h = new StringBuilder();
            for (byte x : d.digest()) h.append(String.format("%02x", x & 255));
            if (!h.toString().equals(sha256)) throw new IOException("sidik");
            return utuh = !batal;
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e.toString()); }
        finally { in.close(); if (!utuh) f.delete(); }
    }
}
