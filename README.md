# LiteHome TV 1.1

Launcher Android TV mandiri untuk Android 8 atau lebih baru. Paket `id.litehome.launcher`. Tidak memakai izin internet, WebView, iklan, akun, layanan latar belakang, atau komponen KanalKu. Semua aplikasi yang menyediakan pintasan dapat dibuka. Tidak ada penguncian anak di launcher ini.

## Memakai remote

- Tekan OK untuk membuka aplikasi. Tahan OK pada aplikasi untuk memindahkannya ke Favorit atau mengembalikannya ke daftar aplikasi. Pilihan tersimpan di TV.
- Video USB membuka pemilih video lokal Android. OK untuk jeda atau lanjut. Kiri dan kanan melompat 10 detik. Kembali menutup video. Format ditentukan dekoder TV. Jika tidak ada pemilih dokumen, gunakan Pengelola berkas (AnExplorer) atau Pemutar TV (TCL) bila terpasang dan menyediakan pintasan.
- HDMI & TV memakai daftar input Android. Jika input tidak muncul atau gagal dibuka, gunakan tombol Input remote.
- Beranda → Jadikan LiteHome pilihan Home. Ikuti pilihan sistem bila tersedia. Jangan menonaktifkan Google TV. Uji Home, Kembali dan restart. Jika firmware membatasi Home, gunakan sebagai aplikasi.
- Beranda → Cek launcher aktif menampilkan pilihan sistem. Gunakan Pilih ulang beranda bawaan untuk membuka pengaturan Home jika tersedia. Buka beranda bawaan hanya berlaku sekali.

## Pengembangan

Buka folder proyek di Android Studio dengan JDK 17 dan SDK 34. Dari terminal di root proyek jalankan `bash gradlew assembleDebug`. Jika menggunakan Gradle lokal gunakan Gradle 8.9. Uji struktur dengan `python3 alat/check.py`. APK uji ditandatangani kunci debug sementara. Pembaruan langsung memerlukan kunci yang sama. Simpan kunci rilis tersendiri sebelum distribusi produksi.

## ADB

Gunakan alamat dan port koneksi di halaman utama Debugging nirkabel TV. Ganti alamat contoh sesuai TV.

```bash
TV=192.168.1.15:40367
adb connect "$TV"
adb -s "$TV" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$TV" shell am start -n id.litehome.launcher/.Main
adb -s "$TV" shell dumpsys meminfo id.litehome.launcher
```

Pemulihan jika Home tidak dapat digunakan

```bash
adb -s "$TV" shell cmd package set-home-activity --user 0 com.google.android.apps.tv.launcherx/.home.HomeActivity
adb -s "$TV" shell input keyevent 3
```

## Versi 1.1

Main terdaftar langsung sebagai kandidat Home. Pemasangan tidak memaksa pergantian beranda. Pada TCL G13, cek apakah komponen Google TV di atas tercantum sebelum memulihkan melalui ADB. Firmware dapat membatasi perubahan. Paket terpisah dari LiteHome 1.0 sehingga favorit perlu dipilih ulang. Buka 1.0 dari daftar aplikasi Google TV jika diperlukan. Ikon dimuat saat digambar, maksimum 64 × 64 piksel, dan dilepas ketika Android memberi sinyal UI tersembunyi. Pemakaian RAM harus diukur langsung di perangkat.
