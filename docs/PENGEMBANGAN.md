# Mengembangkan KanalKu

Buka folder utama repositori di Android Studio, atau jalankan:

```bash
./gradlew assembleDebug
```

APK rilis butuh kunci tanda tangan. Salin `keystore.properties.contoh` menjadi `keystore.properties`, isi, lalu jalankan `./gradlew assembleRelease`. Tanpa Gradle, pakai `alat/buat_apk.sh`.

Menjalankan semua uji:

```bash
pip install -r alat/requirements.txt && playwright install chromium
bash alat/uji.sh
```

Tampilan ditulis di `desain/`, bukan di `app/src/main/assets`. Setelah mengubahnya, jalankan `python3 alat/buat_aset.py`.

## Isi folder

| Folder | Isi |
| --- | --- |
| `app/src/main/java` | Kode Android: aturan (`Core`), daftar video lewat API resmi (`Feed`), halaman HP (`PhoneServer`) |
| `app/src/main/assets` | Tampilan jadi, dibuat otomatis dari `desain/` |
| `desain/` | Sumber tampilan TV dan HP, gambar, dan huruf |
| `alat/` | Skrip pembuat aset, APK, dan uji |
| `docs/` | Gambar panduan dan catatan pengembang |
| `uji/` | Uji aturan aplikasi dan uji tampilan |

## Merilis versi baru

1. Naikkan `VERSI_KODE` dan `VERSI_NAMA` di `gradle.properties`.
2. Catat perubahannya di `CHANGELOG.md`.
3. Di tab **Actions → Uji dan buat APK**, pilih **Run workflow**. APK yang ditandatangani muncul sebagai draf di **Releases**.

Alur ini butuh tiga Secrets: `KUNCI_API`, `KUNCI_JKS` (kunci tanda tangan dalam base64), dan `KUNCI_SANDI` (alias, sandi penyimpanan, dan sandi kunci, dipisah spasi).

## Menghentikan aplikasi dari jauh

Aplikasi membaca `status.txt` di repositori publik [kanalku-status](https://github.com/triresal/kanalku-status) saat dibuka dan setiap 5 menit.

- Isi `aktif`: aplikasi berjalan.
- Isi `berhenti`: layar "KanalKu sedang istirahat" muncul di semua perangkat yang memakai APK rilis, biasanya dalam 5-10 menit. Baris kedua menjadi pesannya.
- File tidak terbaca padahal internet jalan: aplikasi berhenti setelah 24 jam.

Alamat filenya ada di `Status.java`.

## Kunci YouTube Data API

Simpan kunci di `app/src/main/assets/kunci-api.txt` sebelum membuat APK. File ini tidak ikut diunggah. Batasi kuncinya di Google Cloud untuk paket `com.layaranak.tv` dengan sidik SHA-1 kunci rilis, dan hanya untuk YouTube Data API v3. Jatah hariannya dipakai bersama oleh semua pemasangan.

## Rencana 1.1: penghitung perangkat aktif

- Berkas kecil `hadir.txt` ditaruh sebagai aset di Releases repo `kanalku-status`. GitHub menghitung unduhan aset (`download_count`).
- Saat dibuka, aplikasi mengambil berkas itu paling banyak sekali sehari. Tanggal terakhir hanya disimpan di perangkat. Tidak ada ID atau data lain yang dikirim, dan gagal mengambil tidak memengaruhi aplikasi.
- Jumlah aktif harian = selisih `download_count` dari hari sebelumnya, dicatat otomatis setiap hari lewat Actions.
- Sebelum dirilis: perbarui PRIVASI.md dan layar Privasi, dan pastikan setiap pengambilan memang menambah hitungan.
- Batasannya: versi 1.0 tidak terhitung, dan perangkat yang tidak dibuka tidak terlihat.
