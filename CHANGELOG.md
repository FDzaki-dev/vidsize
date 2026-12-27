# Changelog

## Batch 148: geser tab + refactor UI premium tahap 3 (Riwayat)

- Bar tab dan isi tab Resizer bisa digeser kiri/kanan; isi mengikuti jari.
- Riwayat: keadaan kosong berbingkai, kepala seksi berisi jumlah hasil, garis pemisah aksi di kartu.
- NOT VERIFIED di CI/HP.

## Batch 147: ganti tab Resizer seketika

- Tak ada lagi area kosong sekejap saat pindah tab.
- Durasi potong ganda dalam kurung dihapus (sudah ada di dok), jadi info video tetap dua baris.
- NOT VERIFIED di CI/HP.

## Batch 146: tata letak editor Resizer

- Pratinjau maksimal 26% tinggi layar dan selebar rasio video, supaya tab langsung terlihat (juga di GIF dan Kompres).
- Baris waktu ganda dihapus; info video jadi dua baris; jarak halaman Resizer dirapatkan.
- Pindah tab tak lagi menampilkan dua isi bertumpuk.
- NOT VERIFIED di CI/HP.

## Batch 145: refactor UI premium tahap 2 (editor Resizer)

- Keadaan kosong "Pilih video" = bingkai bidik (dipakai Resize, GIF, Kompres).
- Dok ekspor menampilkan ringkasan potongan, rasio, dan resolusi di atas tombol.
- Tab pengaturan minimal 48dp + garis penanda aktif; judul seksi bergaris (juga di Ekspor Batch).
- NOT VERIFIED di CI/HP.

## Batch 144: rapikan Beranda dari tangkapan layar + temuan run #83

- Synthwave Noir: cakram hanya di kartu utama (dulu menabrak motif kartu alat); kisi tak lagi melintasi baris aksi; latar diredam.
- Jarak huruf judul kartu/baris dirapatkan ("Kompres Video" tak perlu dikecilkan); blok permata diberi dasar.
- 2 temuan SpotBugs `Signature.kt` disaring. 3 berkas kode karena tabrakan tersebar di ornamen, huruf, dan layar.
- NOT VERIFIED di CI/HP.

## Batch 143: refactor UI premium tahap 1 (Beranda) + temuan run #82

- Header bergaya editorial; kartu utama memakai deret bingkai rasio dan baris aksi bergaris rambut.
- Kartu alat diberi motif khas (batang ukuran, tumpukan hasil); kepala seksi bergaris; baris permata ikut sudut tema.
- `ui/theme/Signature.kt` baru. SpotBugs `SF_SWITCH_NO_DEFAULT` `drawHeroArt` disaring sempit.
- NOT VERIFIED di CI/HP.

## Batch 142: tema Midnight Neon diganti Synthwave Noir

- Palet aspal/indigo/magenta-violet sesuai spesifikasi tema 04; sudut 2dp; judul berjarak 0,14em, label monospace.
- Relief keras tanpa blur (3 lapis ekstrusi, lekuk bergaris tegas); ornamen horizon grid terukir + cakram surya terbelah.
- Enum `MIDNIGHT_NEON` dipertahankan: pilihan tema tersimpan tetap berlaku.
- 6 berkas kode: tema tersebar di warna, bentuk, huruf, kedalaman, ornamen, label. NOT VERIFIED di CI/HP.

## Batch 141: pratinjau tema proporsional + temuan run #80

- Pratinjau = miniatur Beranda berskala (teks, radius, ornamen ikut mengecil); tinggi kartu seragam; latar panel polos.
- Kisi lazy diganti kisi biasa (menghilangkan 4 EI_EXPOSE_REP2 `LazyGridDsl.kt`); 2 NP `$composer` `ThemeScreen.kt` disaring.
- NOT VERIFIED di CI/HP.

## Batch 140: panel Tema berpratinjau + temuan run #79

- `ThemeScreen.kt` (baru) menggantikan menu dropdown tema: kisi kartu pratinjau per tema.
- 3 temuan SpotBugs `SilentInstaller.kt` direfaktor (executor + `AtomicBoolean`), tanpa filter.
- 5 berkas kode (+1 tes arsitektur): layar baru menyentuh tema dan navigasi. NOT VERIFIED di CI/HP.

## Batch 139: update otomatis + pemasangan senyap

- Saat app dibuka: cek rilis dan unduh otomatis.
- `SilentInstaller.kt` (baru): `PackageInstaller` tanpa dialog; dipasang saat app ditinggalkan dari Beranda, atau lewat tombol. Ditunda selama ekspor.
- Cadangan: pemasang sistem lama bila sesi senyap gagal.
- 5 berkas kode (+1 tes arsitektur): perubahan kontrak (izin + receiver baru). NOT VERIFIED di CI/HP.

## Batch 138: temuan analisis dibereskan + laporan lebih rinci

- Cast Riwayat (`VideoHistoryStore.kt`, `MainActivity.kt`) diganti loop/`intersect`; perilaku sama.
- `FitText.kt` masuk filter `$composer`; aturan `InjectDispatcher` dimatikan dengan bukti di `detekt.yml`.
- Panel: kolom rincian + daftar temuan per alat dengan baris kode (`temuan.py`). Artifact memuat daftar yang sama, lengkap.
- NOT VERIFIED di CI/HP.

## Batch 137: panel summary Laporan diringkas

- Panel hanya memuat status Lulus/Gagal dan lini masa, keduanya bisa dilipat (`.github/scripts/ringkasan.sh`).
- Ringkasan setup-gradle dan anotasi notice dimatikan. Isi artifact laporan tidak berubah.

## Batch 136: workflow Laporan paralel + label artifact baru

- Matrix 5 part, part sementara digabung lalu dihapus; logika dipindah ke `.github/scripts/`.
- Laporan +MARKERS, ENV_RAW, detektDebug, lint lengkap, stack tes, deprecation Gradle, assembleDebug, durasi job.
- Artifact: `VS_report_batch-<B>_run-<N>`, isi `laporan-untuk-claude.txt`.
- Kedua workflow: cache read-only saat push, concurrency cancel. NOT VERIFIED di CI.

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
