import com.layaranak.tv.*;
import org.json.JSONObject;
import java.io.File;
import java.util.HashMap;

public class CekRilis {
    static Status cek(String versi) throws Exception {
        Status s = new Status(T.peta(new HashMap<String,String>()), false, versi);
        s.cek(System.currentTimeMillis());
        JSONObject hasil = s.isi(System.currentTimeMillis(), 33, "2026-12-30");
        System.out.println("Terpasang " + versi + ", GitHub " + hasil.getString("github") + ", update " + hasil.has("baru"));
        if (hasil.getBoolean("cekGagal")) throw new Exception("Gagal membaca GitHub");
        return s;
    }
    public static void main(String[] args) throws Exception {
        JSONObject b = cek("1.2").baru(32);
        String terbaru = b.getString("nama");
        if (cek(terbaru).baru(33) != null) throw new Exception("Versi sama ditawarkan");
        if (!new Unduh().ambil(b.getString("apk"), b.getString("sha256"), new File("latest.apk"), p -> {}))
            throw new Exception("Unduhan gagal");
        System.out.println("Unduh dan SHA-256 APK GitHub cocok");
    }
}
