# Changelog

## Batch 135: repo dirapikan + label CI diringkas

- README baru: menu pintasan + Sorotan yang bisa dilipat; detail pindah ke `docs/`.
- Tambah templat issue/PR, `CONTRIBUTING.md`, `.editorconfig`.
- Hapus `docs/archive/`, `FILE_MANIFEST.txt`; `MICRO_POLISH_GUIDE.md` pindah ke `docs/`. Riwayat lama ada di git.
- Label workflow: `APK` dan `Laporan`; artifact `Vidsize-1.<run>.apk`, `Vidsize-laporan-<run>`, `Vidsize-log-gagal-<run>`. Nama file workflow, tag, dan versi tetap.
- Kode Kotlin tidak diubah. NOT VERIFIED di CI.

## Batch 134: penanda "Vidsize" pada setiap log logcat app + teks tak lagi dipotong "…"

User (2 Des 2026, setelah v133; berkas `logcat_20261202_082623_*.txt` app 1.159, Android 16): "beri marker pada setiap logcat milik app biar gak ketukar project lain. sekalian perbaiki seluruh teks yang terindikasi mengalami ellipsis!!".

**Marker (`LogcatSource.kt`, `LogcatScreen.kt`):**
- Berkas paket log baru = `Vidsize_logcat_<ts>_<uuid>.txt` (dulu `logcat_*`, tanpa penanda proyek). `listHistory` kini 3 pola (`Vidsize_logcat_%`, `logcat_%` lama, `dump_%` lama) dan `LogcatSource.isLogFile` dipakai layar untuk judul baris riwayat, sehingga berkas lama tetap muncul.
- Header: `Aplikasi: Vidsize (<package>)` + baris `Marker:`; judul bagian `===== Vidsize: <judul> =====`; SETIAP baris bagian logcat (`APP_LOG`, `ALL_BUFFERS`, termasuk stacktrace bagian gagal) diawali `[Vidsize] ` (isi baris tetap mentah, tak ada penjelasan buatan). Keluaran `dumpsys` (gfxinfo/meminfo) tak diberi awalan.
- Tag `Log.*` `LogcatSource` -> `VidsizeLogcatSource`; semua tag app kini berawalan `Vidsize`.
- Tak diubah: `crash_*`/`error_*`/`jank_*` (retensi + dokumen merujuk awalan itu; judul isinya sudah memuat "Vidsize").

**Ellipsis (`MainActivity.kt`, `VideoPickerScreen.kt`, `LogcatScreen.kt`, `ui/theme/FitText.kt` BARU):**
- Semua `TextOverflow.Ellipsis` (17 titik) dihapus. Tempat bertinggi tetap -> `FitText`: judul app bar (Beranda/Logcat/Pemilih video), label + deskripsi kartu alat Beranda (tinggi 152dp), label aksi kartu Riwayat (4 slot sama lebar). `FitText` mengecilkan huruf bertahap sampai 72%; bila masih tak muat, batas baris dilepas sehingga teks utuh membungkus. `VideoPickerScreen.kt` memakai salinan privat `PickerFitTitle` (berkas itu MANDIRI di ArchUnit).
- Tempat yang tingginya boleh mengikuti isi -> membungkus penuh tanpa `maxLines`: judul/subjudul/detail kartu Riwayat, "Permata tersembunyi" + deskripsi, baris alat, nama berkas/folder di Pemilih video, judul/detail baris riwayat Logcat, nama berkas Ekspor Batch (dulu terpotong diam-diam oleh `maxLines = 1`).
- Tak diubah (bukan elipsis): label tab kustom (`softWrap=false`, `Visible`), tombol `softWrap=false`, `OutlinedTextField` `singleLine`.
- Konsekuensi disengaja: tinggi kartu Riwayat tak lagi seragam (menggantikan keputusan Batch 103); bake kedalaman dibuat per tinggi yang muncul.

**Verifikasi:** detekt 0 (5 berkas, konfigurasi proyek); kotlinc tanpa classpath (5 berkas + `ui/theme`): galat bertipe-sintaks 31 -> 31 (identik v133, semuanya `variable expected` dari delegasi tanpa classpath), selisih galat hanya `unresolved reference`/`cannot infer` dari kode baru; harness Kotlin murni (replika logika, BUKAN kode asli) memeriksa konstanta bertemplate, nama berkas, `isLogFile`, awalan per baris. **NOT VERIFIED:** kompilasi Gradle/Compose, lintDebug, SpotBugs, ArchUnit, tampilan di HP (termasuk keterbacaan `FitText` di font besar dan dampak tinggi kartu Riwayat pada bake).

## Batch 133: tema "Midnight Forest" dikoreksi dari hijau/teal ke biru tengah malam yang dingin

User (2 Des 2026, setelah v132; tangkapan layar Beranda tema Midnight Forest): "saya expect ada warna biru tengah malam 🌃 yang vibes nya cold sih, bukan warna teal....".

**Akar masalah (dari tangkapan layar + kode):** palet Batch 132 = zamrud `#4ADE98` + teal bulan `#7FE5E0` di atas hijau pinus `#0F2B25`; latar, kartu, ubin, ikon, dan ornamen semuanya hijau/teal. Tangkapan layar yang sama membuktikan v132 terkompilasi dan tema itu tampil di HP.

**Perubahan (5 berkas kode; HANYA warna, nama/enum/kunci simpan/bentuk/tipografi/komposisi ornamen tetap):**
- `Color.kt`: palet `Forest*` -> dua warna senada biru es `#78B0FF` (hue 215) + biru embun beku `#B9CCFF` (hue 224) di atas biru malam `#0D1C36`; kartu `#1A2F52`, varian `#091428`, teks `#E8F0FF`/`#AFC2E6`, tinta `#06132B`, outline `#3A5A8C`. Tak ada hue teal/hijau (160-200) tersisa.
- `Theme.kt`: `ForestColors` (`primaryContainer` `#1B3F7A`, `secondaryContainer` `#25356B`, lima `withContainers` `#0B1730`..`#29456F`).
- `Depth.kt`: `ForestDepth` (badan `#2B4B82`->`#182D55`, sumur `#0A1530`/`#1B3260`, bayangan `#010612`, sorot `#BCD2FF`).
- `Ornaments.kt`: latar `forestBackdrop` (gradien `#11295A`->`#0D1C36`->`#050C1D`, cahaya bulan + kabut biru embun/biru es, tiga lapis pinus biru malam `#18356A`/`#0A1A38`/`#040C1E`, vinyet `#02060F`), ornamen kartu + hero. Konstanta privat `ForestMint`/`ForestTeal` diganti nama `ForestIce`/`ForestFrost` (+ `ForestMoon` `#EAF2FF`); "kunang-kunang" kini bintik es berpendar (fungsi `firefly` tetap).
- `MainActivity.kt`: hanya satu baris komentar.

**Disengaja:** tak ada efek/animasi baru, tak ada bake tambahan (beban GPU sama dgn v132; aturan Batch 83/98); dibedakan dari Midnight Blue Glass (indigo + sekunder cyan) dgn biru baja dingin tanpa cyan/ungu.

**Verifikasi:** detekt 0 (5 berkas, konfigurasi proyek); kotlinc tanpa classpath pada 5 berkas tema = 1484 galat, multiset galat IDENTIK dgn v132 (0 galat sintaks); `MainActivity.kt` selisih 1 baris komentar; tak ada sisa hex/identifier hijau-teal Forest; kontras dihitung (teks/latar 14,8:1, teks/kartu 11,7:1, tinta/biru es 8,3:1, tinta/ujung gradien hero 11,2:1, biru embun/`primaryContainer` 6,5:1); nuansa palet dicek lewat mock PIL (BUKAN render Compose). **NOT VERIFIED:** kompilasi Gradle/Compose, lintDebug, SpotBugs, tampilan biru di HP.

## Batch 132: tombol "Batalkan" tak lagi terpecah + tema baru "Midnight Forest"

User (2 Des 2026, setelah v131; tangkapan layar Resize/Edit Video + log jank): "perbaiki tampilan button yang aneh (mis. Batal kan, dst). lalu buat tema baru yaitu "Midnight Forest", dengan perpaduan 2 warna senada berserta ornamen yang khas".

**Akar masalah tombol (dari kode + tangkapan layar):** dok progres Resizer = `Row(SpaceBetween)` berisi `Text` tanpa bobot + `OutlinedButton`. Teks "Memproses video… 60%" memakan seluruh lebar baris, tombol terjepit ke lebar minimum, dan label "Batalkan" membungkus jadi "Batal/kan". Pola sama ada di dok Kompres.

**Perubahan (5 berkas kode):**
- `MainActivity.kt`: dok progres Resizer + Kompres: `Text` berbobot 1 (maks 2 baris), jarak 12dp, label tombol `maxLines = 1, softWrap = false`; label tombol hasil (Bagikan, Buka di Galeri, Detail) di layar GIF dan Kompres juga tak membungkus. `ThemePreference.MIDNIGHT_FOREST` + label "Midnight Forest" + pemetaan ke `AppThemeStyle`; ikon alat Beranda (`HomeToolCard`, `HomeGemRow`) seragam warna primer tema, seperti Burgundy/Cosmic.
- `Color.kt`: palet `Forest*` (zamrud `#4ADE98` + teal bulan `#7FE5E0` di atas hijau pinus malam `#0F2B25`; kontras teks/latar 13,6:1, tinta/zamrud 9,7:1).
- `Theme.kt`: `AppThemeStyle.MIDNIGHT_FOREST`, `ForestColors` (wadah Material opak), `ForestShapes` (6/12/18/24/32dp), `isDark`; tipografi memakai `Typography` bawaan.
- `Depth.kt`: `ForestDepth` (badan hijau pinus, sorot hijau-pucat cahaya bulan) + `depthSpecFor`.
- `Ornaments.kt`: ornamen khas "hutan pinus di bawah bulan" (Canvas, statis, Random berbenih, tanpa aset): latar = gradien malam, cahaya bulan (cincin + busur sabit + 3 berkas sinar), bintang, kabut, tiga lapis barisan pinus (`addPine`/`addPineRow`), 16 kunang-kunang, vinyet; kartu = tiga pinus mungil + dua kunang-kunang; hero = bulan sabit tinta + dua lapis pinus tinta.

**Disengaja:** tak ada animasi/efek berat (aturan GPU Batch 83/98); tak ada `ForestTypography` (batas 5 berkas); logika ekspor/navigasi/persistence tak disentuh.

**Verifikasi:** detekt 0 (5 berkas, konfigurasi proyek); kotlinc parse 0 galat sintaks (galat tanpa-classpath `MainActivity.kt` 3551 -> 3561, berkas tema 1390 -> 1484, semuanya `unresolved reference`/inferensi); kurung seimbang; kontras palet dihitung; geometri pinus/berkas sinar/hero dicek lewat porting PIL (bukan render Compose). **NOT VERIFIED:** kompilasi Gradle/Compose, lintDebug, SpotBugs, tampilan di HP.

**Log jank terlampir (2 frame):** MAIN total 20,5 md (gpu 15,6), HOME total 60,7 md (layout 21,3; frame pertama); `Bake` 46.086.820 dari 48 MB (evictions 7, directDraws 652). Tidak diubah (di luar permintaan).

## Batch 131: "Edit ulang" Riwayat punya banyak opsi (Resize, Kompres, Video ke GIF), hasil selalu berkas baru

User (2 Des 2026, setelah v130): "tambahkan opsi lain untuk edit ulang. jangan cuman bisa resize doang!! (hasil edit ulang tidak boleh menimpa berkas asli sebelumnya)".

**Akar masalah (dari kode):** tombol "Edit ulang" di kartu Riwayat langsung membuka Resizer (atau Video ke GIF untuk entri GIF) dgn video sumber asli. Kompres dan Video ke GIF tak bisa diturunkan dari hasil, entri `COMPRESS` jatuh ke Resizer dgn pengaturan hampir bawaan, dan hasil tak bisa dijadikan sumber edit berikutnya.

**Perubahan (1 berkas kode, `MainActivity.kt`):**
- `ReeditSheet` (lembar bawah, pola sama dgn panel Simpan GIF): "Edit ulang" kini membuka daftar pilihan per jenis entri (`ReeditAction.forKind`). VIDEO: Resize ulang (pengaturan sama), Edit hasil ini, Kompres hasil ini, Jadikan GIF dari hasil ini, Kompres video sumber, Jadikan GIF dari video sumber. COMPRESS: Kompres video sumber, Edit hasil ini, Jadikan GIF dari hasil ini, Resize video sumber, Jadikan GIF dari video sumber. GIF: Atur ulang GIF, Resize video sumber, Kompres video sumber. Entri `GIF_COMPRESS` lama tetap memakai jalur lama (jatuh ke `onEditFailed`).
- `CompressorScreen` menerima `CompressPrefill` (sumber + potongan, meniru `GifPrefill`); `GifPrefill` fps/lebar kini nullable (null = bawaan layar); fungsi `prefillTrimRange` (`trimEndMs <= trimStartMs` = seluruh video) dipakai Resizer/Kompres/GIF; `freshResizePrefill` membuka Resizer dgn semua pengaturan bawaan.
- `StudioScreen`: `onEditAgain(entry, action, uri)`; sumber diprobe (`isVideoPlayable`, Dispatchers.IO) SEBELUM layar tujuan dibuka. Hasil entri dicari lewat `resolveHistoryResultUri` (salinan Galeri dulu, lalu berkas privat). Hasil hilang -> toast dan tetap di Riwayat; video sumber hilang -> alur lama (`onEditFailed`).

**Tidak menimpa berkas lama (permintaan user):** tiap pilihan hanya membuka layar tujuan dgn sumber terisi. Ekspor berikutnya tetap memakai nama UUID baru (`resized_/compressed_/gif_<uuid>` di cache), baris MediaStore baru, dan entri Riwayat baru; berkas hasil/sumber sebelumnya hanya dibaca. Lembar menampilkan catatan itu.

**Verifikasi:** detekt 0 (`MainActivity.kt`, konfigurasi proyek); kotlinc parse 0 galat sintaks (galat tanpa-classpath 3459 -> 3551, semuanya `unresolved reference`/inferensi dari kode baru; pola sama dgn Batch 130); kurung seimbang; harness logika `ReeditAction.forKind` + `prefillTrimRange` lulus (10 pemeriksaan). NOT VERIFIED: kompilasi Gradle/Compose, lintDebug, SpotBugs, perilaku di HP.

## Batch 130: Riwayat membuang entri yang salinan Galerinya sudah dihapus app lain

User (2 Des 2026, setelah v129; rekaman layar + log jank): "kenapa tab riwayat masih menyimpan berkas yang sudah terhapus via eksternal app?!!".

**Akar masalah (dari kode + rekaman layar):** `VideoHistoryStore.getAll()` hanya membaca JSON di SharedPreferences dan tak pernah memeriksa berkas. Tiap entri menyimpan `publicUri` (salinan Galeri di Pictures/Movies/VideoResizer) DAN salinan privat di `cacheDir` (`outputFilePath`; pada GIF `thumbnailPath` = berkas yang sama). Menghapus lewat Galeri/pengelola berkas hanya membuang baris MediaStore, jadi kartu tetap tampil (thumbnail terbaca dari salinan privat), tombol "Buka" mengarah ke URI mati (placeholder rusak "1 Jan 1970" di rekaman) dan "Bagikan" memakai URI mati. Selain itu `StudioScreen` memuat daftar sekali (`LaunchedEffect(Unit)`), sehingga kembali dari Galeri pun daftar tak diperbarui.

**Perubahan (2 berkas kode):**
- `VideoHistoryStore.kt`: `pruneMissingGalleryCopies(context)` membuang entri ber-`publicUri` yang baris MediaStore-nya sudah tak ada (query bawaan juga menyaring item di sampah) atau berkasnya tak bisa dibuka (`FileNotFoundException`), beserta berkas privatnya (hasil + thumbnail). Jawaban ragu (provider tak menjawab, bukan URI `content://`, `SecurityException`/galat lain) = entri dipertahankan. Entri tanpa `publicUri` tak disentuh. `remove(id)` kini memakai `removeAll(ids)` privat; `add`/`removeAll` `@Synchronized`; pemeriksaan lambat berjalan di luar kunci dan penulisan hanya membuang id yang terbukti hilang, supaya entri baru dari ekspor yang selesai di sela tak tertimpa.
- `MainActivity.kt` (`StudioScreen`): daftar dimuat ulang tiap ON_RESUME (observer lifecycle; observer baru juga menerima event susulan sehingga sekaligus jadi muat awal), didahului pemangkasan di `Dispatchers.IO`; hasil yang sama tak diganti agar kartu tak recompose; id terpilih yang baru dibuang dikeluarkan dari mode pilih.

**Disengaja:** entri tanpa `publicUri` (gagal publish) tak dipangkas walau berkas privatnya hilang; item yang dipulihkan dari sampah Galeri setelah terpangkas tak kembali ke Riwayat.

**Log jank terlampir:** tab STUDIO hanya 1 frame (12,4 md vs tenggat 11,6; gpu 4,3 md), bukan penyebab keluhan. Tab GIF 53/53 frame melewati tenggat (dicatat di PROJECT_STATE Risiko butir 10; tak diubah).

**Verifikasi:** `VideoHistoryStore.kt` dikompilasi penuh terhadap stub Android (kotlinc 0 galat) + 11 pemeriksaan perilaku lulus dgn ContentResolver palsu (baris hilang -> dibuang, FileNotFound -> dibuang, provider null/IAE/SecurityException/skema `file:` -> dipertahankan, tanpa `publicUri` -> dipertahankan, berkas privat entri terbuang terhapus, PFD ditutup, prune kedua idempoten, `add`/`remove`/`deleteWithFiles` tetap benar); detekt 0 (2 berkas, konfigurasi proyek); `MainActivity.kt` kotlinc parse 0 galat sintaks (galat tanpa-classpath 3446 -> 3459, semuanya `unresolved reference`/inferensi dari kode baru); kurung seimbang. NOT VERIFIED: kompilasi Gradle/Compose, SpotBugs, perilaku di HP dgn MediaStore nyata.

## Batch 129: pratinjau diparkir di awal potongan setelah handle akhir dilepas

User (setelah v128, menjawab tawaran opsi): "ya, ganggu banget itumah" — sisa delay Play pertama setelah handle akhir dilepas.

**Akar masalah (dari kode):** handle akhir dilepas -> pratinjau diparkir di frame akhir (end-150 md) -> Play harus loncat ke awal lewat seek EXACT (bilas codec + decode ulang dari keyframe).

**Perubahan (1 berkas kode, `MainActivity.kt`, `VideoEditorPreview`, 1 baris):** `onDragEnd` handle akhir kini memarkir pratinjau di awal potongan (seek EXACT selagi jeda), sama seperti handle awal; Play selalu instan. Konsekuensi disengaja: frame akhir terlihat selama menggeser handle akhir (keyframe terdekat), bukan lagi sebagai frame tepat setelah dilepas.

**Verifikasi:** kotlinc parse 0 galat sintaks (jumlah galat tanpa-classpath sama dgn v128: 3446); detekt 0; kurung seimbang. NOT VERIFIED: kompilasi Gradle/Compose, SpotBugs, hilangnya semua delay Play di HP.

## Batch 128: Play pratinjau trim tak lagi tertunda (regresi Batch 127)

User (setelah v127): "kenapa setiap playback selalu delay sepersekian detik?!!".

**Akar masalah (dari kode):** Batch 127 membuat setiap Play dari awal potongan memanggil seek EXACT (bilas codec + decode ulang dari keyframe, puluhan-ratusan md) walaupun pratinjau sudah diparkir tepat di awal potongan (handle awal dilepas, video baru, putaran selesai): seek itu tak mengubah apa pun tetapi menunda frame pertama.

**Perubahan (1 berkas kode, `MainActivity.kt`, `VideoEditorPreview`):** Play melewati seek bila posisi sudah di awal potongan (toleransi 40 md); seek EXACT hanya bila posisi di luar rentang atau `playFromTrimStart` dan belum terparkir di awal. Saat putaran selesai pratinjau langsung kembali ke awal potongan (seek EXACT selagi jeda) sehingga Play berikutnya instan. Polling kini juga berkunci `startMs`.

**Sisa delay (by design):** Play pertama setelah handle AKHIR dilepas, karena pratinjau diparkir di frame akhir agar titik potong terlihat dan harus loncat ke awal.

**Verifikasi:** kotlinc parse 0 galat sintaks (jumlah galat tanpa-classpath sama dgn v127: 3446); detekt 0; kurung seimbang. NOT VERIFIED: kompilasi Gradle/Compose, SpotBugs, hilangnya delay di HP.

## Batch 127: handle trim tidak lagi meleset + pratinjau trim diputar dari awal potongan

User (2 Des 2026, Video ke GIF): "handle kegemukan jadi trim sering meleset" dan "preview video yang di trim tidak pernah benar-benar diputar dari awal bagian trim".

**Akar masalah (dari kode):** (1) `TrimHandle` memakai batang 16dp berpusat di titik trim dan zona sentuh 48dp berpusat untuk kedua handle: tepi yang terlihat meleset +-8dp (~0,5 dtk pada klip 21,6 dtk), dan saat berdekatan handle yang digambar belakangan memenangkan seluruh area tumpang-tindih. (2) `seekPreview` selalu `CLOSEST_SYNC` (keyframe terdekat, bisa sebelum/sesudah awal potongan); `togglePlay` hanya mengulang bila posisi di luar rentang; setelah menggeser handle akhir pratinjau diparkir 150 ms sebelum akhir sehingga Play hanya memutar 150 ms.

**Perubahan (1 berkas kode, `MainActivity.kt`; `VideoEditorPreview` + `TrimHandle`, berlaku di Resizer/GIF/Kompres):**
- Handle: titik trim = tepi LUAR handle (sama dgn tepi bingkai aksen); batang 10dp (dari 16dp) dan mengecil bila pilihan sempit; zona sentuh 28dp ke luar + 20dp ke dalam (dibatasi setengah lebar pilihan) sehingga dua zona tak pernah tumpang-tindih; koreksi tepi `barCorrectionPx` dan param `handleWidthPx` dihapus; `TrimHandle` +`isStart`, +`selectionWidthPx`, +`onDragEnd`.
- Pratinjau: `playFromTrimStart` (menyala saat video baru, handle digeser, putaran selesai; padam saat user memindahkan posisi di linimasa atau mulai memutar) -> Play mulai tepat di awal potongan (seek `EXACT`); handle dilepas -> seek `EXACT` ke titik trim (selama menggeser tetap `CLOSEST_SYNC`); pratinjau dengan trim tersimpan langsung ke awal potongan; polling berhenti tepat di akhir potongan (tidur <= sisa waktu, maks 100 ms). Scrub/ketuk linimasa tetap mempertahankan posisi (Batch 99).

**Verifikasi:** kotlinc parse 0 galat sintaks (sisa galat = noise tanpa classpath, sama dgn sebelum perubahan); detekt 0 (`MainActivity.kt`, kontrol positif terbukti mendeteksi); kurung seimbang. NOT VERIFIED: kompilasi Gradle/Compose, SpotBugs, perilaku di HP (ketepatan handle, Play dari awal potongan, kehalusan seek `EXACT` pada video 1080p).

## Batch 126: palet kontinu — Target ukuran mendarat di 97-99% target

Tangkapan layar user (v125): Target 14 MB -> 12,9 MB; percobaan 31,9% -> 12,9 MB tetapi 35,8% -> 15,9 MB: ukuran melompat ~3 MB karena palet turun bertingkat (63 -> 31) di 35%, sehingga pencarian tak bisa mendarat di antaranya.

**Perubahan (2 berkas kode):** `GifEncoder.kt`: `GifQualityProfile.paletteCap(percent)` interpolasi linear (255 @ 85, 127 @ 65, 63 @ 35, 31 @ 10) menggantikan ambang bertingkat; `GifSizeTargetSearch.DEFAULT_SLOPE` 0,013 (dari klip user). `GifEncoderTest.kt`: ekspektasi palet 70% = 159; tes palet kontinu.

**Uji nyata (encode sungguhan, klip gerak-tinggi):** 10 kasus (Tinggi/Standar x 3,0/4,5/5,5/6,5/8,0 MB): semua 97-99% target dalam 3-4 percobaan (sebelumnya terburuk 89%).

**Verifikasi:** kotlinc 0 galat; 32 tes lulus; detekt 0 (2 berkas). NOT VERIFIED: Gradle/Compose, SpotBugs, hasil nyata di HP.

## Batch 125: Target ukuran bisa mengecilkan resolusi bila Kompres wajar tak cukup

Rekaman layar user (v123/v124): klip 429 frame 540x540 Tinggi, Target 14 MB -> percobaan 70% 34,1 MB; 24,7% 20,2 MB; 10% 18,9 MB -> peringatan "tidak tercapai". Kompres saja tak bisa mencapai 14 MB pada klip ini.

**Perubahan (4 berkas kode):** `GifEncoder.kt`: `GifTargetPlan` (persen maya -> persen Kompres + skala lebar; di bawah 30% Kompres terkunci dan lebar mengecil sampai 60%). `GifExporter.kt`: `export(..., shrinkToTarget)`, tiap percobaan memakai lebar terskala. `MainActivity.kt`: centang "Kecilkan resolusi bila perlu" (bawaan aktif) di panel Simpan; kartu hasil mencatat "Resolusi diturunkan dari N"; peringatan disesuaikan. `GifEncoderTest.kt`: tes `GifTargetPlan` -> 17 tes.

Keputusan: aturan "jangan menurunkan resolusi otomatis" (Batch 117) dilonggarkan hanya di mode Target ukuran dengan centang eksplisit yang bisa dimatikan; FPS tidak pernah diubah otomatis.

**Verifikasi:** kotlinc 0 galat; 32 tes lulus; detekt 0 (4 berkas); kurung `MainActivity.kt` seimbang; skala ukuran vs lebar terukur ~lebar^1,84; simulasi dari angka user: 14 MB tercapai ~13,7 MB di lebar ~421. NOT VERIFIED: Gradle/Compose, SpotBugs, hasil nyata di HP.

## Batch 124: ekspor mode Target ukuran lebih cepat (histogram dipakai ulang)

User: "buruan". Pass decode sampel palet diulang di tiap percobaan padahal histogramnya sama.

**Perubahan (2 berkas kode):** `GifExporter.kt`: `Session.histogramCache` dipakai ulang antar percobaan (`forPass` menyalin, hasil disalin balik); hasil encoding tidak berubah. `GifEncoderTest.kt`: tes `buildPalette` tak mengubah histogram (urutan ukuran palet berganti) -> 16 tes.

**Verifikasi:** kotlinc 0 galat; 31 tes lulus; detekt 0 (2 berkas). NOT VERIFIED: Gradle/Compose, SpotBugs, waktu ekspor di HP.

## Batch 123: Target ukuran memakai anggaran (hasil 12,5 MB dari target 14 MB)

User (setelah v121): "meleset 12,5 MB" / "dibawah 14 MB": hasil hanya 89% target karena pencarian berhenti pada ambang 85% dan persen kompres bertingkat.

**Perubahan (3 berkas kode):** `GifEncoder.kt`: Kompres kontinu (`GifTolerance.weightedFractional`, `GifQualityProfile.ofExact` + `toleranceWeighted`); `GifSizeTargetSearch` persen Double resolusi 0,1, `CLOSE_ENOUGH` 0,96, `AIM_FRACTION` 0,985, `MAX_PASSES` 5. `GifExporter.kt`: memakai `ofExact` dan `toleranceWeighted`. `GifEncoderTest.kt`: tes disesuaikan + tes toleransi pecahan monoton dan kedekatan >= 90% target.

**Uji nyata (encode sungguhan, klip gerak-tinggi):** 98-99% target dalam 2-4 percobaan (Tinggi 3/4,5/6,5 MB; Standar 3/4,5 MB); terburuk Standar 6,5 MB = 89% (lompatan palet di p=85).

**Verifikasi:** kotlinc 0 galat; 30 tes lulus; detekt 0 (3 berkas). NOT VERIFIED: Gradle/Compose, SpotBugs, lama ekspor di HP, video asli.

## Batch 122: SpotBugs run #62 + log percobaan Target ukuran

Laporan user setelah v121: "meleset 12,5 MB" (arah belum jelas). Run #62: build hijau; SpotBugs 2 temuan `BC_BAD_CAST_TO_ABSTRACT_COLLECTION` di `GifSizeTargetSearch`.

**Perubahan (4 berkas kode):** `GifEncoder.kt`: `GifSizeTargetSearch` memakai loop eksplisit (perilaku sama) + `summary()`; `GifExporter.kt`: `Success.passLog`; `MainActivity.kt`: kartu hasil menampilkan "Percobaan: 70% -> 20.4 MB; 47% -> 13.6 MB" pada mode Target; `GifEncoderTest.kt`: tes ringkasan.

**Verifikasi:** kotlinc 0 galat; 30 tes lulus (pengganti JUnit buatan sendiri); detekt 0 (4 berkas). NOT VERIFIED: Gradle/Compose, SpotBugs, perilaku Target ukuran di HP, penyebab "meleset 12,5 MB".

## Batch 121: Mode "Target ukuran" (maks 14 MB) — persen Kompres dicari otomatis

User (setelah v120): "tampilan doang yang downgrade. ukuran nya nggak!!"; usulan target ukuran disetujui: "target ukuran maks 14 MB".

**Perubahan (4 berkas kode):**
- `GifEncoder.kt`: `GifSizeTargetSearch` — mencari persen Kompres tertinggi yang hasilnya <= target, maks 4 encoding (mulai 70%, interpolasi sekan di ln(ukuran), terjepit antara persen layak tertinggi dan persen gagal terendah; percobaan terakhir tanpa hasil layak = 10%).
- `GifExporter.kt`: `export(..., targetBytes)` -> `exportToTarget` (percobaan ke berkas `.try`, terbaik dipromosikan ke keluaran, `.try` dibersihkan); `Success.compressPercentUsed` + `targetReached`; progres gabungan antar percobaan.
- `MainActivity.kt` (`GifScreen`): panel Simpan: "Target ukuran" (bawaan aktif) + slider "Ukuran maksimum" 1..14 MB (bawaan 14); Kompres manual hanya bila target dimatikan; kartu hasil menampilkan "Kompres otomatis N%" dan peringatan "Target N MB tidak tercapai" bila perlu.
- `GifEncoderTest.kt`: 2 tes pencarian (berat/ringan/mustahil; kurva ukur tak log-linear untuk 4 target) -> 15 tes.

Resolusi dan FPS tetap tidak diubah otomatis (aturan Batch 117).

**Verifikasi:** kotlinc 0 galat; 30 tes lulus (pengganti JUnit buatan sendiri); detekt 0 (4 berkas); kurung `MainActivity.kt` seimbang. NOT VERIFIED: Gradle/Compose, SpotBugs, lintDebug, ArchUnit, lama ekspor multi-pass di HP, hasil pada video asli.
