# Build & rilis

[Beranda](../README.md) · [Fitur](FEATURES.md) · [Build](BUILD.md) · [Struktur](STRUCTURE.md) · [Changelog](../CHANGELOG.md)

## CI (disarankan)

| Workflow | Berkas | Keluaran |
|---|---|---|
| **APK** | `.github/workflows/build.yml` | GitHub Release + `Vidsize-1.<run>.apk` |
| **Laporan** | `.github/workflows/android-artifact.yml` | `VS_report_batch-<B>_run-<N>` (7 hari, non-blocking) |

Keduanya berjalan otomatis saat push ke `main`, atau manual dari tab Actions.

Cache Gradle hanya ditulis saat run manual atau terjadwal (mingguan); push hanya membaca.

## Penandatanganan

- Secret repo `RELEASE_KEYSTORE_PASSWORD` wajib ada.
- `release.keystore` harus tetap ter-commit di repo. Menggantinya membuat APK lama tak bisa diperbarui.

## Lokal

Butuh JDK 17, Android SDK (compileSdk 35), dan Gradle 8.7 (tanpa wrapper).

```bash
gradle assembleDebug
```
