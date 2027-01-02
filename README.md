# LiteHome TV 1.0

Launcher Android TV mandiri untuk Android 8 atau lebih baru. Paket `id.litehome.tv`. Tidak memakai izin internet, WebView, iklan, akun, layanan latar belakang, atau komponen KanalKu. Semua aplikasi yang menyediakan pintasan dapat dibuka. Tidak ada penguncian anak di launcher ini.

## Memakai remote

- Tekan OK untuk membuka aplikasi. Tahan OK pada aplikasi untuk memindahkannya ke Favorit atau mengembalikannya ke daftar aplikasi. Pilihan tersimpan di TV.
- Video USB membuka pemilih video lokal Android. OK untuk jeda atau lanjut. Kiri dan kanan melompat 10 detik. Kembali menutup video. Format ditentukan dekoder TV. Jika tidak ada pemilih dokumen, gunakan Pengelola berkas (AnExplorer) atau Pemutar TV (TCL) bila terpasang dan menyediakan pintasan.
- HDMI & TV memakai daftar input Android. Jika input tidak muncul atau gagal dibuka, gunakan tombol Input remote.
- Beranda → Jadikan LiteHome pilihan Home. Ikuti pilihan sistem bila tersedia. Jangan menonaktifkan Google TV. Uji Home, Kembali dan restart. Jika firmware membatasi Home, gunakan sebagai aplikasi.
- Beranda → Kembalikan beranda bawaan menonaktifkan alias Home milik LiteHome saja. Jika bermasalah, jalankan perintah pemulihan lalu tekan Home.

## Pengembangan

Buka folder proyek di Android Studio dengan JDK 17 dan SDK 34. Dari terminal di root proyek jalankan `bash gradlew assembleDebug`. Jika menggunakan Gradle lokal gunakan Gradle 8.9. Uji struktur dengan `python3 alat/check.py`. APK uji ditandatangani kunci debug sementara. Pembaruan langsung memerlukan kunci yang sama. Simpan kunci rilis tersendiri sebelum distribusi produksi.

## ADB

Gunakan alamat dan port koneksi di halaman utama Debugging nirkabel TV. Ganti alamat contoh sesuai TV.

```bash
TV=192.168.1.15:40367
adb connect "$TV"
adb -s "$TV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$TV" shell am start -n id.litehome.tv/.Main
adb -s "$TV" shell dumpsys meminfo id.litehome.tv
```

Pemulihan jika Home tidak dapat digunakan

```bash
adb -s "$TV" shell pm disable-user --user 0 id.litehome.tv/.Home
adb -s "$TV" shell input keyevent 3
```
