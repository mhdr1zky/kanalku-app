# KanalKu Uji 1.6 • TV Saya

## Mulai tanpa mengganti beranda

Pasang varian debug **KanalKu Uji** (com.layaranak.tv.uji). Ikon KanalKu lama, data, PIN dan pembaruannya tetap terpisah. Buat PIN khusus pengujian dan pilih minimal satu kanal. APK uji dari GitHub Actions tidak menyertakan kunci YouTube Data API. Uji fitur TV dan berkas lokal tanpa mengandalkan hasil pencarian atau pemuatan daftar video YouTube. Jika Android menolak penggantian APK uji karena sertifikat berbeda, jangan hapus KanalKu utama.

1. Hubungkan flashdisk atau HDD yang terbaca di TV.
2. Pilih **Orang tua → Atur TV → Video USB & penyimpanan → Putar satu video** untuk menguji berkas. Gunakan **Pilih video untuk anak** untuk menyimpan izin satu video dari pemilih dokumen Android. Sambungkan media yang sama saat ingin memutarnya kembali.
3. Di **Aplikasi & izin anak**, pilih aplikasi lalu **Izinkan untuk anak**. Bintang menandai akses anak. Gunakan cara yang sama di **HDMI & siaran TV** bila firmware menyediakan sumbernya. Untuk menghapus izin, pilih item itu lagi. Untuk video, gunakan **Kelola video anak**.
4. Kembali ke **TV Saya**. Pastikan hanya pilihan yang disetujui yang muncul. Coba tombol arah, OK dan Kembali. Uji juga saat USB dilepas dan setelah TV dimulai ulang.
5. Hubungkan HP melalui **Orang tua → Lewat HP**. Saat video diputar di pemutar lokal KanalKu, uji jeda, lanjut, geser waktu, volume dan berhenti. OK menjeda atau melanjutkan. Kiri dan kanan melompat 10 detik. Kembali menutup pemutar.

Pemilih dokumen dapat menangguhkan kendali HP selama dua menit. Jika pilih berkas tidak tersedia, coba **Pemutar bawaan TCL** atau **Pengelola berkas** dari menu orang tua. Pemutar bawaan hanya bisa dibuka bila firmware menyediakan pintasan. Tanpa pemilih dokumen yang mendukung izin persisten, video tidak bisa disimpan ke daftar anak. Format video bergantung pada dekoder TV. Untuk input yang tidak muncul, gunakan tombol Input di remote TV.

**Batas PIN** berlaku pada menu KanalKu. Memilih satu aplikasi atau HDMI memberikan akses ke seluruh isi aplikasi atau sumber itu. Waktu menonton dan kendali HP berlaku dalam pemutar KanalKu. Membuka aplikasi eksternal dapat mengakhiri sesi HP. Tombol pintas remote dan menu sistem tetap dikendalikan TV.

## Home opsional dan pemulihan

- Buka **Orang tua → Atur TV → Beranda & Google TV → Jadikan KanalKu pilihan Home**. Setujui permintaan sistem bila tersedia, lalu uji tombol Home. Jika tidak ada pemilih, Anda tetap dapat menggunakan KanalKu sebagai aplikasi. Perilaku saat TV dinyalakan ditentukan firmware.
- **Buka Google TV** membuka beranda sistem sekali. **Kembalikan beranda bawaan** menonaktifkan komponen Home KanalKu saja. Jangan menonaktifkan launcher bawaan.
- Jika perlu, jalankan perintah ini di Termux yang sudah terhubung ke TV. Sesuaikan alamat dan port utama ADB. Perintah ini hanya berlaku untuk varian uji.

```bash
HOME="$PREFIX/var/adb-home" adb -s 192.168.1.15:40367 shell pm disable-user --user 0 com.layaranak.tv.uji/com.layaranak.tv.BerandaTV
```

Tekan tombol Home lalu pilih Google TV jika diminta. Varian rilis utama menggunakan nama paket berbeda.
