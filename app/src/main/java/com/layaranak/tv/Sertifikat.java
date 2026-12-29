package com.layaranak.tv;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * GitHub memakai sertifikat Let's Encrypt, yang belum dikenal Android 7.0 ke bawah. Di sana sertifikat akarnya
 * dibawa sendiri. Daftar bawaan Android tetap diperiksa lebih dulu, dan nama situsnya tetap harus cocok.
 */
public class Sertifikat {
    /** Tiap sertifikat dibaca satu-satu, karena Android 5 tidak membaca beberapa PEM sekaligus. */
    public static List<X509Certificate> urai(String pem) throws GeneralSecurityException, IOException {
        List<X509Certificate> l = new ArrayList<X509Certificate>();
        CertificateFactory f = CertificateFactory.getInstance("X.509");
        String akhir = "-----END CERTIFICATE-----";
        for (int i = pem.indexOf("-----BEGIN"), j; i >= 0; i = pem.indexOf("-----BEGIN", j)) {
            j = pem.indexOf(akhir, i) + akhir.length();
            if (j < i) break;
            l.add((X509Certificate) f.generateCertificate(new ByteArrayInputStream((pem.substring(i, j) + "\n").getBytes("US-ASCII"))));
        }
        return l;
    }

    private static X509TrustManager pemeriksa(KeyStore k) throws GeneralSecurityException {
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(k);
        for (TrustManager t : f.getTrustManagers()) if (t instanceof X509TrustManager) return (X509TrustManager) t;
        throw new GeneralSecurityException("tanpa pemeriksa");
    }

    /** Pemeriksa bawaan, ditambah akar yang dibawa sendiri. */
    public static X509TrustManager gabung(String pem) throws GeneralSecurityException, IOException {
        KeyStore k = KeyStore.getInstance(KeyStore.getDefaultType());
        k.load(null, null);
        int n = 0;
        for (X509Certificate c : urai(pem)) k.setCertificateEntry("akar" + n++, c);
        final X509TrustManager bawaan = pemeriksa(null), sendiri = pemeriksa(k);
        return new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] c, String a) throws CertificateException { bawaan.checkClientTrusted(c, a); }
            public void checkServerTrusted(X509Certificate[] c, String a) throws CertificateException {
                try { bawaan.checkServerTrusted(c, a); } catch (CertificateException e) { sendiri.checkServerTrusted(c, a); }
            }
            public X509Certificate[] getAcceptedIssuers() {
                X509Certificate[] a = bawaan.getAcceptedIssuers(), b = sendiri.getAcceptedIssuers(), r = new X509Certificate[a.length + b.length];
                System.arraycopy(a, 0, r, 0, a.length);
                System.arraycopy(b, 0, r, a.length, b.length);
                return r;
            }
        };
    }

    public static SSLSocketFactory pabrik(String pem) throws GeneralSecurityException, IOException {
        SSLContext s = SSLContext.getInstance("TLS");
        s.init(null, new TrustManager[]{gabung(pem)}, null);
        return s.getSocketFactory();
    }
}
