# Kebijakan privasi KanalKu

Berlaku sejak versi 1.0, 28 Desember 2026. Bagian bertanda **1.1** berlaku mulai versi 1.1.

KanalKu dibuat untuk anak dan diatur oleh orang tua. Prinsipnya sederhana: KanalKu tidak mengumpulkan data anak.

## Yang disimpan di perangkat

PIN, persetujuan orang tua, daftar kanal, daftar video, video yang diblokir, pilihan favorit dan pengaturan mode tontonan, posisi terakhir menonton, waktu nonton, dan pengaturan. Semuanya hanya ada di perangkat Anda dan hilang saat aplikasi atau datanya dihapus. Daftar video dari YouTube disimpan paling lama 30 hari.

## Yang tidak dikumpulkan

KanalKu tidak meminta nama, foto, lokasi, atau akun. KanalKu tidak punya server sendiri, pelacak, atau iklan.

## Layanan YouTube

KanalKu memakai YouTube API Services untuk menampilkan daftar video, gambar, dan ikon kanal, serta memutar video dengan pemutar YouTube dalam mode privasi. Saat itu YouTube menerima alamat IP dan data teknis pemutaran sesuai kebijakannya sendiri. Kata yang diketik orang tua saat mencari kanal baru juga dikirim ke YouTube, tanpa identitas pengguna. Pencarian di dalam kanal hanya terjadi di perangkat.

- [Ketentuan Layanan YouTube](https://www.youtube.com/t/terms)
- [Kebijakan Privasi Google](https://policies.google.com/privacy)

Dengan memakai KanalKu, Anda juga menyetujui Ketentuan Layanan YouTube. KanalKu tidak meminta Anda masuk ke akun Google atau YouTube.

## Pemeriksaan layanan

Saat dibuka dan setiap 5 menit, aplikasi membaca satu berkas publik di GitHub untuk mengetahui apakah KanalKu masih aktif. Kalau berkas itu tidak terbaca selama 24 jam padahal internet jalan, aplikasi berhenti sementara. Tidak ada data pengguna yang dikirim. GitHub melihat alamat IP seperti pada kunjungan situs biasa.

**1.1:** Berkas itu juga berisi pesan untuk orang tua dan keterangan versi terbaru. Beberapa kali sehari aplikasi membaca daftar kanal untuk pencarian. Versi baru diunduh dari GitHub hanya setelah orang tua memilih **Perbarui**.

## Menghitung perangkat aktif (1.1)

Sekali sehari aplikasi mengambil satu berkas kecil dari GitHub, dan GitHub menghitung berapa kali berkas itu diambil. Dari situ pembuat KanalKu tahu kira-kira berapa perangkat yang memakainya. Tidak ada ID perangkat, nama, daftar kanal, atau tontonan yang dikirim. Hasilnya hanya jumlah, dan bisa dilihat siapa saja di [laporan KanalKu](https://github.com/triresal/kanalku-status/blob/main/LAPORAN.md).

## Atur lewat HP

Gunakan jaringan Wi-Fi tepercaya yang sama. Sambungan lokal menggunakan HTTP tanpa enkripsi. Pindai QR atau masukkan kode sekali pakai saat layar **Lewat HP** terbuka. Browser menyimpan kunci sesi di tab HP. Selama KanalKu terbuka di TV, HP yang dipasangkan dapat mengatur kanal, mengirim pembaruan aplikasi, dan mengendalikan video di semua menu. Tab Remote menerima judul video, posisi, durasi, volume dan sebagian antrean dari TV. Video tetap diputar di TV.

Untuk mencabut akses semua HP, pilih **Orang tua → Lewat HP → Putuskan HP** atau keluar dari aplikasi TV.

## Perubahan dan kontak

Perubahan kebijakan ditulis di halaman ini. Pertanyaan bisa ditulis di [kanalku-app/issues](https://github.com/triresal/kanalku-app/issues). Halaman itu publik, jadi jangan tulis data pribadi atau data anak.
