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
| `alat/` | Skrip pembuat aset, APK, uji, dan daftar kanal |
| `docs/` | Gambar panduan dan catatan pengembang |
| `uji/` | Uji aturan aplikasi dan uji tampilan |

## Merilis versi baru

1. Naikkan `VERSI_KODE` dan `VERSI_NAMA` di `gradle.properties`.
2. Catat perubahannya di `CHANGELOG.md`.
3. Di tab **Actions → Uji dan buat APK**, pilih **Run workflow**. APK yang ditandatangani muncul sebagai draf di **Releases**.

Sebelum menerbitkannya, jalankan juga **Actions → Uji update di Android**. Alur itu memasang 1.1 di beberapa emulator HP dan TV, memperbaruinya dari dalam aplikasi dengan tombol remote, dan mencoba sakelarnya. Tidak ada rilis atau hitungan yang berubah.

Alur ini butuh tiga Secrets: `KUNCI_API`, `KUNCI_JKS` (kunci tanda tangan dalam base64), dan `KUNCI_SANDI` (alias, sandi penyimpanan, dan sandi kunci, dipisah spasi).

## Menghentikan aplikasi dari jauh

Aplikasi membaca satu berkas di repositori publik [kanalku-status](https://github.com/triresal/kanalku-status) saat dibuka dan setiap 5 menit: `status.txt` untuk versi 1.0, dan `kabar.json` untuk versi 1.1 ke atas. Keduanya bisa dihentikan sendiri-sendiri.

- Isi `aktif`: aplikasi berjalan.
- Isi `berhenti`: layar "KanalKu sedang istirahat" muncul di semua perangkat yang memakai APK rilis, biasanya dalam 5-10 menit, berikut pesannya.
- Berkas tidak terbaca padahal internet jalan: aplikasi berhenti setelah 3 hari. Di versi 1.0 setelah 24 jam.

Pesan, versi terbaru, dan versi minimal juga ditulis di `kabar.json`. Caranya ada di README repositori itu.

Alamat filenya ada di `Status.java`.

## Menambah kanal ke daftar pencarian

Daftarnya ada di `app/src/main/assets/kanal.json`. Aplikasi versi 1.1 ke atas membacanya dari cabang `main`, paling sering 6 jam sekali, jadi kanal baru bisa dicari tanpa rilis baru.

Di tab **Actions → Daftar kanal**, pilih **Run workflow**, lalu isi tautan atau nama @ kanalnya dan nama yang tampil. Beberapa sekaligus: `@satu=Nama Satu, @dua=Nama Dua`. Memakai sekitar 3 unit per kanal, tanpa jatah pencarian.

## Kunci YouTube Data API

Simpan kunci di `app/src/main/assets/kunci-api.txt` sebelum membuat APK. File ini tidak ikut diunggah. Batasi kuncinya di Google Cloud untuk paket `com.layaranak.tv` dengan sidik SHA-1 kunci rilis, dan hanya untuk YouTube Data API v3. Jatah hariannya dipakai bersama oleh semua pemasangan.
