# Changelog

## Batch 169: lompat 5 detik + notifikasi

- Tombol di samping jeda = mundur/maju 5 dtk dengan notifikasi geser (dijumlahkan bila beruntun; juga untuk ketuk ganda).
- Pindah entri: panah di samping penghitung + notifikasi arah (juga saat usap).
- Perbaiki lompat ke 0 bila durasi belum terbaca saat kontrol tersembunyi.
- NOT VERIFIED di CI/HP.

## Batch 168: tombol sebelumnya/berikutnya

- Penampil Riwayat: overlay sebelumnya/berikutnya mengapit tombol jeda (juga pada GIF); ikut fade bersama kontrol.
- NOT VERIFIED di CI/HP.

## Batch 167: perbaiki build + nama log seragam

- Kembalikan `ThinSlider` yang terhapus di Batch 166 (build gagal run 193).
- Artifact log gagal: `VS_log_batch-<B>_run-<N>`, seragam dengan laporan.
- NOT VERIFIED di CI/HP.

## Batch 166: kecerahan/volume lewat usap

- Usap vertikal kiri = kecerahan, kanan = volume; indikator vertikal fade di samping tombol jeda tanpa memunculkan panel.
- Slider datar di bilah bawah (Batch 165) dihapus.
- NOT VERIFIED di CI/HP.

## Batch 165: slider kecerahan + volume

- Penampil Riwayat: slider berlabel ramping; ruang bilah dicadangkan agar pratinjau tak tertutup.
- Perbaiki peringatan Kotlin dan sisa SpotBugs run #105.
- NOT VERIFIED di CI/HP.

## Batch 164: jendela pratinjau penuh

- Pratinjau Riwayat & layar penuh editor menutup area status bar/poni; isi tak lagi bergeser saat kontrol tampil/sembunyi.
- SpotBugs run #104: bagi ketuk ganda pakai pecahan; noise sintetis disaring sempit.
- NOT VERIFIED di CI/HP.

## Batch 163: pratinjau lengkap + poles Riwayat

- Pratinjau: bilah geser waktu, putar/jeda, bisukan, ketuk ganda lompat 5 dtk, mode imersif, bilah aksi berlabel.
- Grid: dikelompokkan per tanggal, sudut membulat, durasi gaya jam.
- NOT VERIFIED di CI/HP.

## Batch 162: pratinjau Riwayat + grid polos

- Ketuk entri = pratinjau layar penuh (geser antar-entri, video/GIF diputar); detail pindah ke menu.
- Grid: thumbnail persegi polos 3 kolom, tanpa kartu/teks/tombol menu.
- NOT VERIFIED di CI/HP.

## Batch 161: Riwayat tampilan grid seragam

- Tombol beralih Daftar/Grid di header Riwayat; pilihan tersimpan.
- Ubin seragam (thumbnail persegi, 2 baris teks), semua aksi lewat menu, mode pilih tetap jalan.
- NOT VERIFIED di CI/HP.

## Batch 160: pratinjau dan filmstrip sinkron saat ganti video

- Pratinjau langsung menampilkan video baru (PlayerView dibuat per pemutar); status putar ikut direset.
- Filmstrip: decode satu per satu, coba ulang dan cadangan decode agar tak kosong.
- NOT VERIFIED di CI/HP.

## Batch 159: pemuatan konten dipercepat

- Pemilih video: daftar disiapkan saat app dibuka dan di-cache; thumbnail di-cache.
- Filmstrip trim: muncul bertahap, memakai keyframe, bisa dibatalkan, di-cache.
- Riwayat: daftar tampil dulu, pemangkasan berkas hilang menyusul.
- NOT VERIFIED di CI/HP.

## Batch 158: senja orbital Cosmic Dusk

- Pegunungan + matahari terbit diganti lengkung planet, pita atmosfer, bintang senja, dan satelit kecil.
- Temuan SpotBugs run #98 (`IM_BAD_CHECK_FOR_ODD`) hilang bersama kode pegunungan.
- NOT VERIFIED di CI/HP.

## Batch 157: latar Cosmic Dusk dirancang ulang

- Latar baru: pita galaksi, rasi, bulan sabit, planet bercincin, matahari terbit, pegunungan berlapis.
- Bayangan kartu tema ini diperlemah (garis potong di bawah judul).
- NOT VERIFIED di CI/HP.

## Batch 156: tema Cosmic Dusk

- Cosmic Orange diganti Cosmic Dusk (palet, tipografi, radius, latar, kartu, hero, tombol utama bergradien); pilihan tersimpan tetap berlaku.
- NOT VERIFIED di CI/HP.

## Batch 155: tema Nocturnal Mangrove; warning Node 20

- Midnight Forest diganti Nocturnal Mangrove (palet, latar, kartu, hero, kedalaman, radius); pilihan tersimpan tetap berlaku.
- CI: `actions/download-artifact` v5 -> v7 (Node 24).
- NOT VERIFIED di CI/HP.
