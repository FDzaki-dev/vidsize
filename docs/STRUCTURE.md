# Struktur repositori

[Beranda](../README.md) · [Fitur](FEATURES.md) · [Build](BUILD.md) · [Struktur](STRUCTURE.md) · [Changelog](../CHANGELOG.md)

```text
.
├── .github/          workflow CI, skrip CI, templat issue & PR
├── app/              modul aplikasi (src/main, src/test)
├── config/           detekt & SpotBugs
├── docs/             fitur, build, struktur, panduan polish
├── gradle/           versi Gradle
├── CHANGELOG.md      15 batch terakhir
├── CONTRIBUTING.md   aturan kontribusi
└── PROJECT_STATE.md  keadaan & keputusan aktif
```

## Berkas terlindungi

Ubah secara parsial saja: berkas `*.gradle.kts`, `gradle.properties`, `gradle-wrapper.properties`, `.gitignore`, `.gitattributes`, `build.yml`, dan `release.keystore` (hanya di repo, tidak ikut ZIP).
