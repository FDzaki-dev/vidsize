plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Batch 59 — analisis statis detekt, non-blocking. Versi + alasan: lihat root build.gradle.kts.
    id("io.gitlab.arturbosch.detekt")
}

android {
    namespace = "com.example.videoresizer"
    // Batch 104: compileSdk 34 -> 35, dibutuhkan metadata AAR Compose 1.8.x / AndroidX transitifnya (minCompileSdk 35).
    // targetSdk TETAP 34 (perilaku runtime tidak berubah). AGP 8.4.0 hanya memberi PERINGATAN utk compileSdk 35 (diredam di
    // gradle.properties: android.suppressUnsupportedCompileSdk=35). Balik bila CI merah: 34 + BOM 2024.06.00 (long screenshot hilang).
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.videoresizer"
        // Batch 80: minSdk 24 -> 31 (Android 12+, sesuai prioritas proyek); perangkat < Android 12 tak bisa memasang/memperbarui app ini.
        minSdk = 31
        targetSdk = 34
        // versionCode is dynamic (Batch 7): every CI build gets its own
        // code by reading VERSION_CODE_OVERRIDE (set from $GITHUB_RUN_NUMBER
        // in .github/workflows/build.yml) instead of a hand-maintained
        // integer that only changed when someone remembered to bump it —
        // which is why it sat at 13 across Batches 1-6 even though the app
        // itself changed every batch. Offset by 1000 so this can never dip
        // below the old manually-set value regardless of exactly how many
        // times the workflow has run: Android refuses to install an APK as
        // an "update" over one with a higher versionCode already on the
        // device, so this must never go backward. Falls back to 1013
        // (1000 + the old versionCode 13) for any build not running in this
        // CI (e.g. Android Studio), so local builds still work with no env
        // var set.
        val ciBuildNumber = System.getenv("VERSION_CODE_OVERRIDE")?.toIntOrNull()
        versionCode = (ciBuildNumber ?: 13) + 1000
        // AUTOMATED VERSIONING (Batch 22 — standing rule, see
        // PROJECT_STATE.md "Automated versioning rule"): versionName no
        // longer has any hand-maintained per-batch literal to forget to
        // bump. `appVersionMajor` is the ONE constant left here, and it's
        // intentionally not a routine step — only touched for a deliberate
        // breaking/milestone release, never as part of normal batch work.
        // .github/workflows/build.yml's tag/APK-name logic computes the
        // exact same "1.$GITHUB_RUN_NUMBER" string independently in bash
        // (not by grepping this file) — if appVersionMajor is ever
        // deliberately bumped, update the matching literal there too (both
        // sites carry a cross-reference comment).
        val appVersionMajor = 1
        versionName = if (ciBuildNumber != null) "$appVersionMajor.$ciBuildNumber" else "$appVersionMajor.0-dev"
    }

    // IMPORTANT: this keystore (release.keystore, committed at the project root)
    // is the ONLY thing that lets Android treat a newly-built APK as an "update"
    // to a previously-installed one instead of a conflicting different app.
    // Losing/regenerating it means every future install requires uninstalling
    // the old copy first. Do not delete release.keystore or change the alias.
    //
    // The password itself is NOT stored here — this repo may be public, so it's
    // read from an environment variable instead, which GitHub Actions populates
    // from the repository Secret RELEASE_KEYSTORE_PASSWORD (Settings > Secrets
    // and variables > Actions). PKCS12 keystores use one password for both the
    // store and the key, so storePassword and keyPassword are intentionally the
    // same value here. This mirrors exactly what was already set up in this
    // repo's history (commits e5807ce / 4001440) — restored here after it was
    // accidentally getting overwritten back to debug-signing on every update.
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.keystore")
            val releasePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                ?: "not-set-see-github-secrets"
            storePassword = releasePassword
            keyAlias = "videoresizer"
            keyPassword = releasePassword
        }
    }

    buildTypes {
        release {
            // Deliberately left off (isMinifyEnabled/isShrinkResources = true
            // was tried in this repo's history but reverted here for now — R8
            // shrinking is a real risk of stripping something Media3's
            // Transformer needs via reflection, and that's not something that
            // can be verified without a real device test pass). Safe to turn
            // on later once a shrunk build has actually been test-installed.
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // Batch 104: target JVM 1.8 -> 11. Fungsi `inline` dari AAR Compose/AndroidX bertarget 11 TIDAK bisa di-inline ke bytecode 1.8
    // ("Cannot inline bytecode built with JVM target 11 into ... 1.8"); sebaliknya aman. CI memakai JDK 17; D8 men-desugar ke minSdk 31.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    // Build-speed tuning (see CHANGELOG.md, Batch 4): `assembleRelease`
    // otherwise drags in AGP's lintVital analysis pass before it'll produce
    // an APK, which re-parses/re-analyzes the whole module on every build.
    // This CI's only job is producing an installable signed APK, not
    // gating on lint findings, so skip it rather than pay for it every push.
    lint {
        checkReleaseBuilds = false
        // Batch 59 — lintDebug FOKUS & NON-BLOCKING (adaptasi SONIX Batch 531). checkReleaseBuilds=false (Batch 4)
        // TIDAK diubah -> lintVitalRelease tetap lepas dari assembleRelease, jalur rilis utuh; lintDebug hanya jalan
        // lewat `gradle lintDebug` (workflow `android-artifact.yml`).
        abortOnError = false
        warningsAsErrors = false
        // WHITELIST kelas cacat nyata (bukan gaya/i18n/nag versi): WrongConstant, NewApi (minSdk 31),
        // MissingPermission + pemeriksaan performa Compose + locale. Dikeluarkan sengaja: GradleDependency/
        // NewerVersionAvailable (nag versi; Media3 sengaja dipin 1.4.1, lihat komentar dependency di bawah), HardcodedText/
        // ContentDescription (i18n/gaya), UseKtx. ConfigurationScreenWidthHeight TIDAK dimasukkan: baru ada di Compose UI
        // 1.7+ (proyek ini kini BOM 2025.06.01 = 1.8.x; belum dimasukkan agar daftar lint tak berubah). Baseline TIDAK dipakai: baseline menyembunyikan temuan.
        // Run #1 CI: "NonObservableLocale" = Unknown issue id di AGP 8.4 -> DIHAPUS; 6 id lain dikenali.
        checkOnly.addAll(
            listOf(
                "WrongConstant",
                "NewApi",
                "MissingPermission",
                "AutoboxingStateCreation",
                "UseOfNonLambdaOffsetOverload",
                "ConstantLocale"
            )
        )
        // Batch 112 — run #52: 1 isu "ObsoleteLintCustomCheck" (Warning) @ ui-text-release/jars/lint.jar di cache Gradle = pemeriksaan
        // kustom MILIK PUSTAKA (UiTextIssueRegistry, Compose 1.8.x) butuh API lint lebih baru daripada lint AGP 8.4.0, bukan cacat
        // kode proyek. Id whitelist di atas berasal dari registri lain menurut dokumentasi publik (AutoboxingStateCreation = runtime-lint,
        // UseOfNonLambdaOffsetOverload = foundation-lint, sisanya lint inti; isi jar TIDAK diperiksa), jadi pemeriksaan proyek tak berkurang. Akar
        // sebenarnya = AGP 8.4.0 (bump AGP sengaja tidak dikerjakan, lihat PROJECT_STATE.md). WAJIB ditinjau ulang (hapus baris
        // ini sementara) setiap bump AGP/Compose: pemberitahuan yang sama bisa menandai id whitelist yang berhenti dijalankan.
        disable.add("ObsoleteLintCustomCheck")
    }
}

// Batch 59 — detekt FOKUS & NON-BLOCKING (adaptasi SONIX Batch 531): hanya aturan yang temuannya bisa diamati +
// diperbaiki (lihat config/detekt/detekt.yml). `ignoreFailures = true` = temuan tercatat di laporan tapi task TIDAK gagal.
// `autoCorrect = false`: detekt tidak menulis ulang source. Tanpa baseline (menyembunyikan temuan). Task `detekt` polos
// (TANPA type resolution): detektDebug/detektMain akan membaca classpath Kotlin proyek dgn compiler 2.0.21 milik
// detekt 1.23.8 -> tidak dipakai. `assembleRelease` (build.yml) TIDAK bergantung ke `detekt`/`check` -> jalur rilis
// tidak menjalankan analisis; hanya plugin-nya yang dimuat.
detekt {
    toolVersion = "1.23.8"
    buildUponDefaultConfig = true
    allRules = false
    parallel = true
    ignoreFailures = true
    autoCorrect = false
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
}

// Resep resmi detekt (docs "Gradle > Dependencies"): detekt erat dgn versi compiler Kotlin-nya. Pin HANYA konfigurasi
// detekt/detektPlugins ke 2.0.21 (versi build detekt 1.23.8); compile app tetap Kotlin 1.9.24 — konfigurasi
// compileClasspath/kotlin plugin TIDAK disentuh. Sama dgn SONIX.
configurations.matching { it.name == "detekt" || it.name == "detektPlugins" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion("2.0.21")
        }
    }
}

// Batch 59 — SpotBugs (laporan SARIF) OPT-IN utk `.github/workflows/android-artifact.yml`: hanya aktif bila
// `-Pvidsize.spotbugs=true`. Tanpa flag itu, plugin/dependency/task SpotBugs TIDAK dimuat sama sekali -> `build.yml`
// (`assembleRelease`) tak tersentuh. Isi + alasan: config/spotbugs/spotbugs.gradle.kts.
if (providers.gradleProperty("vidsize.spotbugs").isPresent) {
    apply(from = rootProject.file("config/spotbugs/spotbugs.gradle.kts"))
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    // Batch 112: `LocalLifecycleOwner` (MainActivity.kt, pemain video) pindah dari Compose UI (deprecated) ke pustaka ini,
    // package androidx.lifecycle.compose. 2.8.7 = rilis 2.8.x terakhir (rumpun lifecycle 2.8 sama dgn ktx di atas; Kotlin 1.9 aman).
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Batch 104 (user: long screenshot tak berfungsi): BOM 2024.06.00 (Compose UI 1.6.8) TIDAK punya dukungan long screenshot
    // sama sekali — `ScrollCaptureCallback` Compose baru ada di UI 1.7.0-alpha06 (di balik flag), aktif default sejak 1.7.0-alpha07,
    // dan "latar hilang di long screenshot" baru diperbaiki di 1.8.0-alpha07. BOM 2025.06.01 = keluarga Compose 1.8.x: BUKAN ke
    // 1.9+ karena 1.9.0 memakai metadata Kotlin 2.0 (butuh KGP 2.0+, proyek ini Kotlin 1.9.24 + compiler 1.5.14).
    // Balik bila CI merah: "2024.06.00" (+ compileSdk 34, JVM 1.8).
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Media3 Transformer for actual video resizing / re-encoding
    // BUMP (Batch 9): 1.3.1 -> 1.4.1, needed for androidx.media3.effect.FrameDropEffect
    // (frame-rate control feature — not present in 1.3.1). Deliberately NOT
    // bumped past 1.6.0: that release flips the OverlaySettings anchor sign
    // convention (see WatermarkPosition doc comment in VideoResizer.kt),
    // which would silently break watermark/caption placement. 1.4.1 is the
    // first stable release with FrameDropEffect and predates that change.
    implementation("androidx.media3:media3-transformer:1.4.1")
    implementation("androidx.media3:media3-effect:1.4.1")
    implementation("androidx.media3:media3-common:1.4.1")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")

    // Guava — explicit because ImmutableList is referenced transitively by
    // Media3's OverlayEffect API (used for the watermark feature). Likely
    // already pulled in transitively via media3-effect, but a prior real
    // build in this repo's own history (commit dba46ae) hit this as an
    // actual unresolved-reference failure, so it's declared explicitly here
    // too rather than relying on the transitive dependency.
    implementation("com.google.guava:guava:33.2.1-android")

    // OkHttp + Okio (Batch 69) — HANYA untuk AppUpdater.download(): aturan guard streaming mewajibkan
    // ResponseBody.source() -> Okio sink().buffer() (tanpa bytes()/load utuh ke memori). OkHttp 4.12.0 = rilis 4.x
    // terakhir (kompatibel Kotlin 1.9.24, minSdk 21+); Okio dideklarasikan eksplisit dgn versi yang sama dgn
    // transitif OkHttp 4.12.0 agar `okio.sink`/`okio.buffer` pasti ada di classpath kompilasi. isMinifyEnabled = false.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okio:okio:3.6.0")

    // Batch 106 (tab Logcat Aplikasi): Shizuku API 13.1.5 (rilis stabil terakhir, Maven Central) — izin + shell uid 2000 untuk dump
    // logcat semua buffer / dumpsys gfxinfo+meminfo. `provider` = ShizukuProvider (manifest). Hanya dimuat saat tab Logcat dipakai.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // Batch 59 — ArchUnit (aturan arsitektur) utk app/src/test/.../ArchitectureTest.kt, dijalankan HANYA oleh
    // `.github/workflows/android-artifact.yml` (env VIDSIZE_ARCH_REPORT=1; tanpa env itu tes dilewati). `archunit` inti,
    // BUKAN `archunit-junit5`: tes proyek ini JUnit 4. 1.4.2 = versi yang SAMA dgn SONIX. Dependency tes ini tidak
    // ikut APK dan tidak dimuat oleh `assembleRelease`.
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.tngtech.archunit:archunit:1.4.2")
}
