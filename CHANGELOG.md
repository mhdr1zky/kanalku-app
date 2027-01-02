# Catatan perubahan

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/).

## 1.6 - dalam pengujian

- Orang tua dapat memilih KanalKu sebagai beranda jika TV mendukungnya. Google TV tetap terpasang.
- TV Saya menampilkan aplikasi, sumber TV dan video lokal yang disetujui orang tua. Izin dapat dicabut di Atur TV.
- Pemutar lokal memakai dekoder Android, batas waktu KanalKu, dan kontrol HP. Aplikasi eksternal memiliki kontrol sendiri.
- Paket uji terpisah dari pemasangan utama. Lihat [panduan TV](docs/LAUNCHER-TV.md).

## 1.5 - 2027-01-02

- Jeda layar pembuka turun dari 3,6 menjadi 0,5 detik. Beranda dibuat sekali saat dibuka.
- Di **Orang tua → Tampilan → Performa**, pilih Otomatis, Ringan atau Normal. Otomatis menyesuaikan jumlah gambar dan daftar yang disimpan di memori dengan RAM perangkat. Pilihan latar bergerak tetap dihormati.
- Daftar kanal dan Semua Video berbagi permintaan halaman yang sama. Saat RAM menipis, aplikasi melepas daftar yang tidak dipakai tanpa menghentikan video aktif.
- Pemutar dapat digunakan kembali untuk video tunggal. Jam hanya diperbarui di beranda dan kontrol video menyesuaikan frekuensi pembaruan dengan profil perangkat.
- Remote HP tetap tersambung selama KanalKu di layar depan. Gunakan **Putuskan HP** untuk mengakhiri sesi.
- Build rilis memakai R8 dan penciutan resource.

## 1.2 - 2026-12-29

- Gulir daftar video dengan roda mouse atau tarik menggunakan tombol kiri.
- Tarikan tidak membuka video. Guliran di dekat ujung daftar memuat video lama.

## 1.1 - sedang diuji

- **Menu orang tua baru.** Pengaturan waktu ada di satu kartu, dan menu lainnya menjadi ubin berikon.
- **Halaman utama lebih lega.** Jam di kiri, KanalKu di tengah, timer dan Orang tua di kanan, semuanya setinggi sama. Tombol Orang tua menjadi ikon gembok, supaya tidak menarik perhatian anak.
- **Timer untuk anak.** Lingkaran di halaman utama makin habis, dari hijau ke kuning lalu merah, jadi anak yang belum bisa membaca juga tahu.
- **Atur waktu sendiri.** Waktu nonton dan tambahannya per 5 menit, jam tidur per 15 menit. Pilihan jam tidur sekarang 20.00, 20.30, 21.00, dan 21.30.
- **Kecepatan video** 0,5x, 0,75x, dan 1x di bilah kontrol.
- **Pesan dan versi baru.** Kabar dari KanalKu ada di menu orang tua, dan versi baru bisa diperiksa dan diunduh lewat ubin **Update**.
- **Tambah kanal tanpa menunggu jatah.** Pencarian memakai daftar 100 kanal anak dulu. Pencarian di seluruh YouTube bisa dipakai 3 kali sehari.
- **Lebih ringan.** Pindah kanal lebih cepat, guliran halaman utama lebih ringan, dan latar otomatis diam di perangkat dengan RAM kecil.
- Halaman kanal selalu terbuka dari atas.
- Jumlah perangkat aktif dihitung sekali sehari, tanpa ID perangkat. Lihat [kebijakan privasi](PRIVASI.md).

## 1.0 - 2026-12-28

Versi publik pertama.

- Orang tua memilih sendiri dari 30 kanal anak, lalu bisa menambah kanal dengan mengetik namanya, atau menambah kanal, playlist, dan video lewat HP.
- Label "Untuk anak" atau "Cek dulu isinya" saat menambah kanal.
- Video yang ditandai untuk anak didahulukan, dan video khusus dewasa tidak ditampilkan.
- Tahan video di halaman kanal untuk memblokirnya. Kembalikan lewat **Orang tua → Atur video**.
- 50 video terbaru per kanal, dan video lama dimuat saat digulir (sampai 200 video), supaya hemat jatah YouTube.
- Persetujuan orang tua, kebijakan privasi, dan menu yang dikunci PIN.
- Batas waktu nonton per hari dan jam tidur.
- Putar acak, kontrol di tengah, dan pencarian di dalam kanal.
- Volume dan subtitle di dalam bilah kontrol, tanpa menutupi video.
- Tema luar angkasa dan taman bunga.
- Daftar video lewat YouTube Data API, tanpa Shorts, dan pemutar mode privasi.
- Bisa dipakai di TV, set-top box, HP, dan head unit.
