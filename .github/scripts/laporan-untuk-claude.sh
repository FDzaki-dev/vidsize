#!/usr/bin/env bash
# Rakit laporan-untuk-claude.txt dari hasil part matrix. Selalu exit 0; alat tanpa laporan = NOT VERIFIED.
set +e
ARCH=app/build/reports/archunit/archunit-report.txt
SARIF=app/build/reports/spotbugs/spotbugs.sarif
DET_XML=app/build/reports/detekt/detekt.xml
LINT_XML=app/build/reports/lint-results-debug.xml
LINT_TXT=app/build/reports/lint-results-debug.txt
ARCH_EXIT=$(sed -n 's/^ARCH_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
SPOTBUGS_EXIT=$(sed -n 's/^SPOTBUGS_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
STATIC_EXIT=$(sed -n 's/^STATIC_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
TESTS_EXIT=$(sed -n 's/^TESTS_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
TESTS_EXIT=${TESTS_EXIT:-n/a}
ARCH_EXIT=${ARCH_EXIT:-n/a}
SPOTBUGS_EXIT=${SPOTBUGS_EXIT:-n/a}
STATIC_EXIT=${STATIC_EXIT:-n/a}
LINT_EXIT=$(sed -n 's/^LINT_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
LINT_EXIT=${LINT_EXIT:-n/a}
BUILD_EXIT=$(sed -n 's/^BUILD_EXIT=//p' gradle-exit.txt 2>/dev/null | head -n 1)
BUILD_EXIT=${BUILD_EXIT:-n/a}
: > report-arch.tmp
: > report-sarif.tmp
: > report-static.tmp
: > report-tests.tmp

# Kutipan akar masalah dari log Gradle (tanpa baris stack frame): blok FAILURE/"What went wrong",
# baris kompilasi `e:`, task FAILED, lalu ekor log.
excerpt() {
  [ -f "$1" ] || { echo "(log $1 tidak ada)"; return; }
  echo "-- AKAR MASALAH (kutipan $1) --"
  sed -n '/^FAILURE:/,/^\* Try:/p' "$1" | grep -v -E '^\s+at ' | head -n 60
  grep -E '^e: |^> Task .* FAILED|Script compilation error|Could not resolve|Unresolved reference' "$1" | head -n 30
  echo "-- EKOR LOG $1 (40 baris terakhir, tanpa stack frame) --"
  grep -v -E '^\s+at ' "$1" | tail -n 40
}

# --- ArchUnit (baris [PASS] dibuang: hanya header + pelanggaran) ---
NEED_ARCH_LOG=0
if [ -s "$ARCH" ]; then
  A_STATUS=$(sed -n 's/^ARCHUNIT_STATUS=//p' "$ARCH" | head -n 1)
  if [ "$A_STATUS" = "OK" ]; then
    A_VIOL=$(sed -n 's/^VIOLATIONS=//p' "$ARCH" | head -n 1)
    A_RULES=$(sed -n 's/^RULES=//p' "$ARCH" | head -n 1)
    if [ "$A_VIOL" = "0" ]; then
      ARCH_SUMMARY="ArchUnit: LULUS (${A_RULES:-?} aturan, 0 pelanggaran)"
    else
      ARCH_SUMMARY="ArchUnit: ${A_VIOL:-?} PELANGGARAN"
    fi
  else
    ARCH_SUMMARY="ArchUnit: NOT VERIFIED (alat gagal jalan)"
    NEED_ARCH_LOG=1
  fi
  grep -v '^\[PASS\] ' "$ARCH" > report-arch.tmp
else
  ARCH_SUMMARY="ArchUnit: NOT VERIFIED (laporan tidak terbentuk: tes dilewati/gagal; lihat kutipan log)"
  echo "Berkas $ARCH tidak ada." > report-arch.tmp
  NEED_ARCH_LOG=1
fi
if [ "$NEED_ARCH_LOG" = "1" ] || [ "$ARCH_EXIT" != "0" ]; then
  { echo ""; excerpt gradle-tes.log; } >> report-arch.tmp
fi

# --- SpotBugs (SARIF): 1 baris per titik, duplikat digabung "xN" ---
NEED_SB_LOG=0
if [ -s "$SARIF" ] && jq -e '.runs' "$SARIF" > /dev/null 2>&1 && S_COUNT=$(jq '[.runs[].results[]?] | length' "$SARIF" 2>/dev/null) && [ -n "$S_COUNT" ]; then
  if [ "$S_COUNT" = "0" ]; then
    SARIF_SUMMARY="SpotBugs: LULUS (0 temuan)"
  else
    SARIF_SUMMARY="SpotBugs: $S_COUNT temuan"
  fi
  {
    if [ "$S_COUNT" -gt 0 ]; then
      echo "Per aturan (terbanyak dulu):"
      jq -r '[.runs[].results[]?] | group_by(.ruleId) | map({r: .[0].ruleId, n: length}) | sort_by(-.n)[] | "  \(.n)x \(.r)"' "$SARIF" 2>/dev/null | head -n 40
      echo ""
      echo "Titik temuan (noise Kotlin disaring di config/spotbugs/exclude.xml; maks 120; [..] = elemen kode dari logicalLocations SARIF bila ada; setelah | = pesan mentah SpotBugs, dipotong 160 karakter):"
      jq -r '[.runs[].results[]?] | map({k: "\(.ruleId) @ \(.locations[0].physicalLocation.artifactLocation.uri // "?"):\(.locations[0].physicalLocation.region.startLine // 0)", l: ((.locations[0].logicalLocations // []) | map(.fullyQualifiedName // .name // empty) | join(", ") | .[0:160]), m: ((.message.text // "") | gsub("\\s+"; " ") | .[0:160])}) | group_by(.k + "|" + .l + "|" + .m) | map("- \(.[0].k)" + (if .[0].l != "" then " [\(.[0].l)]" else "" end) + (if .[0].m != "" then " | \(.[0].m)" else "" end) + (if length > 1 then " x\(length)" else "" end)) | .[:120][]' "$SARIF" 2>/dev/null
    fi
  } > report-sarif.tmp
else
  SARIF_SUMMARY="SpotBugs: NOT VERIFIED (SARIF tidak terbentuk / tidak valid / jq gagal; lihat kutipan log)"
  echo "Berkas $SARIF tidak ada atau tidak bisa dibaca." > report-sarif.tmp
  NEED_SB_LOG=1
fi
if [ "$NEED_SB_LOG" = "1" ] || [ "$SPOTBUGS_EXIT" != "0" ]; then
  { echo ""; excerpt gradle-spotbugs.log; } >> report-sarif.tmp
fi

# --- detekt + lintDebug (dipindah dari build.yml, Batch 575): diurai hanya bila ada temuan ---
NEED_STATIC_LOG=0
if [ -f "$DET_XML" ]; then
  DET=$(grep -c '<error ' "$DET_XML" 2>/dev/null)
  DET=${DET:-0}
  if [ "$DET" = "0" ]; then
    DET_SUMMARY="detekt: LULUS (0 temuan)"
  else
    DET_SUMMARY="detekt: $DET temuan"
    {
      echo "detekt (maks 60):"
      awk '/<file name=/ { match($0, /name="[^"]*"/); f = substr($0, RSTART + 6, RLENGTH - 7); sub(/.*\/com\/example\/videoresizer\//, "", f) } /<error / { match($0, /line="[0-9]+"/); l = substr($0, RSTART + 6, RLENGTH - 7); match($0, /source="[^"]*"/); s = substr($0, RSTART + 8, RLENGTH - 9); print "- " s " @ " f ":" l }' "$DET_XML" | head -n 60
    } >> report-static.tmp
  fi
else
  DET_SUMMARY="detekt: NOT VERIFIED (detekt.xml tidak terbentuk; lihat kutipan log)"
  echo "Berkas $DET_XML tidak ada." >> report-static.tmp
  NEED_STATIC_LOG=1
fi
if [ -f "$LINT_XML" ]; then
  # Batch 62: XML lint menulis `<issue` lalu baris baru (atribut di baris berikutnya) -> pola lama '<issue ' (dgn spasi)
  # SELALU 0 = "LULUS" palsu di run #2/#3. Pola ERE ini cocok untuk format satu baris maupun multibaris.
  LNT=$(grep -cE '<issue([[:space:]]|$)' "$LINT_XML" 2>/dev/null)
  LNE=$(grep -c 'severity="Error"\|severity="Fatal"' "$LINT_XML" 2>/dev/null)
  LNW=$(grep -c 'severity="Warning"' "$LINT_XML" 2>/dev/null)
  LNT=${LNT:-0}
  LNE=${LNE:-0}
  LNW=${LNW:-0}
  if [ "$LNT" = "0" ]; then
    LINT_SUMMARY="lintDebug: LULUS (0 isu)"
  else
    LINT_SUMMARY="lintDebug: $LNT isu ($LNE error, $LNW warning)"
    {
      echo "lintDebug (maks 60):"
      awk '
        /<issue([ \t]|$)/ { id = ""; sev = ""; msg = ""; file = ""; line = ""; inloc = 0; gid = 0; gsev = 0; gmsg = 0 }
        /(^|[ \t])id="/ && !gid { t = $0; sub(/^.*id="/, "", t); sub(/".*$/, "", t); id = t; gid = 1 }
        /(^|[ \t])severity="/ && !gsev { t = $0; sub(/^.*severity="/, "", t); sub(/".*$/, "", t); sev = t; gsev = 1 }
        /(^|[ \t])message="/ && !gmsg { t = $0; sub(/^.*message="/, "", t); sub(/"[ \t]*>?$/, "", t); msg = substr(t, 1, 120); gmsg = 1 }
        /<location/ { inloc = 1 }
        inloc && file == "" && /(^|[ \t])file="/ { t = $0; sub(/^.*file="/, "", t); sub(/".*$/, "", t); sub(/.*\/com\/example\/videoresizer\//, "", t); sub(/.*\/app\/src\//, "", t); file = t }
        inloc && line == "" && /(^|[ \t])line="/ { t = $0; sub(/^.*line="/, "", t); sub(/".*$/, "", t); line = t }
        /<\/issue>/ { print "- " id " (" sev ") @ " file ":" line " - " msg }
      ' "$LINT_XML" | head -n 60
    } >> report-static.tmp
  fi
else
  LINT_SUMMARY="lintDebug: NOT VERIFIED (lint-results-debug.xml tidak terbentuk; lihat kutipan log)"
  echo "Berkas $LINT_XML tidak ada." >> report-static.tmp
  NEED_LINT_LOG=1
fi
if [ "$NEED_STATIC_LOG" = "1" ] || [ "$STATIC_EXIT" != "0" ]; then
  { echo ""; excerpt gradle-statis.log; } >> report-static.tmp
fi
if [ "${NEED_LINT_LOG:-0}" = "1" ] || [ "$LINT_EXIT" != "0" ]; then
  { echo ""; excerpt gradle-lint.log; } >> report-static.tmp
fi

# --- Tes unit (Batch 645): jumlah dari XML hasil tes (`<testsuite tests= skipped= failures= errors=>`). Tanpa XML = NOT VERIFIED ---
TEST_DIR=app/build/test-results/testReleaseUnitTest
sum_attr() { grep -h -o '<testsuite [^>]*>' "$TEST_DIR"/*.xml 2>/dev/null | grep -o " $1=\"[0-9]*\"" | grep -o '[0-9]*' | awk '{s+=$1} END{print s+0}'; }
if ls "$TEST_DIR"/*.xml > /dev/null 2>&1; then
  T_ALL=$(sum_attr tests)
  T_SKIP=$(sum_attr skipped)
  T_FAIL=$(sum_attr failures)
  T_ERR=$(sum_attr errors)
  T_BAD=$((T_FAIL + T_ERR))
  if [ "$T_BAD" = "0" ] && [ "$T_ALL" -gt 0 ]; then
    TESTS_SUMMARY="Tes unit: LULUS ($T_ALL tes, $T_SKIP dilewati)"
  elif [ "$T_BAD" = "0" ]; then
    TESTS_SUMMARY="Tes unit: NOT VERIFIED (0 tes terbaca dari XML)"
    { echo ""; excerpt gradle-tes.log; } >> report-tests.tmp
  else
    TESTS_SUMMARY="Tes unit: $T_BAD GAGAL (dari $T_ALL tes, $T_SKIP dilewati)"
    {
      echo "Tes gagal (maks 40):"
      awk '/<testcase /{match($0,/classname="[^"]*"/);c=substr($0,RSTART+11,RLENGTH-12);match($0,/ name="[^"]*"/);n=substr($0,RSTART+7,RLENGTH-8)} /<(failure|error) /{m="";if(match($0,/message="[^"]*"/)){m=substr($0,RSTART+9,RLENGTH-10)};print "- " c "." n ": " substr(m,1,160)}' "$TEST_DIR"/*.xml | head -n 40
    } >> report-tests.tmp
  fi
else
  TESTS_SUMMARY="Tes unit: NOT VERIFIED (hasil tes tidak terbentuk: kompilasi tes / Gradle gagal; lihat kutipan log)"
  { echo ""; excerpt gradle-tes.log; } >> report-tests.tmp
fi

# --- Peringatan kompilator Kotlin (Batch 576): baris `w: file://...`, tanpa kode tes, dedupe ---
: > report-kwarn.tmp
if grep -q -E '^> Task :app:compile(Release|Debug)Kotlin$' gradle-build.log 2>/dev/null; then
  grep -h -E '^w: (file://)?/' gradle-build.log 2>/dev/null | grep -v -E '/src/(test|androidTest)/' | sed -E 's#^w: (file://)?.*/com/example/videoresizer/#w: #' | cut -c1-140 | sort -u > kwarn.list
  KW=$(wc -l < kwarn.list | tr -d ' ')
  KW=${KW:-0}
  if [ "$KW" = "0" ]; then
    KWARN_SUMMARY="Peringatan kompilator Kotlin: LULUS (0)"
  else
    KWD=$(grep -c 'deprecated' kwarn.list)
    KWD=${KWD:-0}
    KWARN_SUMMARY="Peringatan kompilator Kotlin: $KW ($KWD deprecated, $((KW - KWD)) lainnya)"
    {
      if [ "$((KW - KWD))" -gt 0 ]; then
        echo "Selain deprecated (maks 40):"
        grep -v 'deprecated' kwarn.list | head -n 40
      fi
      if [ "$KWD" -gt 0 ]; then
        echo "Deprecated (maks 40):"
        grep 'deprecated' kwarn.list | head -n 40
      fi
    } > report-kwarn.tmp
  fi
else
  KWARN_SUMMARY="Peringatan kompilator Kotlin: NOT VERIFIED (tak ada tugas kompilasi Kotlin yang dieksekusi / log tidak ada)"
  echo "Tak ada baris '> Task :app:compile(Release|Debug)Kotlin' yang dieksekusi di gradle-tes.log / gradle-statis.log." > report-kwarn.tmp
fi

# --- detektDebug (type resolution) ---
DD_XML=app/build/reports/detekt/debug.xml
: > report-extra.tmp
if [ -f "$DD_XML" ]; then
  DD=$(grep -c '<error ' "$DD_XML")
  if [ "$DD" = "0" ]; then DD_SUMMARY="detektDebug: LULUS (0 temuan)"; else
    DD_SUMMARY="detektDebug: $DD temuan"
    { echo "--- DETEKTDEBUG (XML mentah, maks 200 baris) ---"; grep -E '<file |<error ' "$DD_XML" | head -n 200; } >> report-extra.tmp
  fi
else
  DD_SUMMARY="detektDebug: NOT VERIFIED (debug.xml tidak terbentuk)"
  { echo "--- DETEKTDEBUG ---"; excerpt gradle-statis.log; } >> report-extra.tmp
fi
if [ "$BUILD_EXIT" = "0" ]; then BUILD_SUMMARY="assembleDebug: LULUS"
elif [ "$BUILD_EXIT" = "n/a" ]; then BUILD_SUMMARY="assembleDebug: NOT VERIFIED"
else BUILD_SUMMARY="assembleDebug: GAGAL (exit $BUILD_EXIT)"; { echo "--- ASSEMBLEDEBUG ---"; excerpt gradle-build.log; } >> report-extra.tmp; fi
if [ -s "$LINT_TXT" ]; then { echo "--- LINTDEBUG LENGKAP ---"; cat "$LINT_TXT"; } >> report-extra.tmp; fi
if grep -q -E '<(failure|error) ' app/build/test-results/testReleaseUnitTest/*.xml 2>/dev/null; then
  { echo "--- STACK TES GAGAL (maks 200 baris) ---"; sed -n '/<\(failure\|error\) /,/<\/\(failure\|error\)>/p' app/build/test-results/testReleaseUnitTest/*.xml | head -n 200; } >> report-extra.tmp
fi
if [ -s gradle-build.log ]; then
  { echo "--- DEPRECATION GRADLE (--warning-mode all, maks 60) ---"; grep -i -E 'deprecat' gradle-build.log | grep -v '^w: ' | sort -u | head -n 60; } >> report-extra.tmp
else
  echo "--- DEPRECATION GRADLE: NOT VERIFIED ---" >> report-extra.tmp
fi
marker() { case "$2" in *"NOT VERIFIED"*) s=NOT_VERIFIED;; *": LULUS"*) s=PASS;; *) s=FAIL;; esac; echo "$1=$s"; }

{
  echo "=== LAPORAN VIDSIZE ==="
  echo "Proyek: ${GITHUB_REPOSITORY##*/} · Commit: ${GITHUB_SHA} · Run: #${GITHUB_RUN_NUMBER} · Cabang: ${GITHUB_REF_NAME}"
  echo "Dibuat (UTC): $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "Gradle exit: ArchUnit=$ARCH_EXIT · Tes=$TESTS_EXIT · SpotBugs=$SPOTBUGS_EXIT · detekt=$STATIC_EXIT · lintDebug=$LINT_EXIT · assembleDebug=$BUILD_EXIT"
  echo ""
  echo "--- MARKERS ---"
  marker ARCHUNIT "$ARCH_SUMMARY"; marker SPOTBUGS "$SARIF_SUMMARY"; marker DETEKT "$DET_SUMMARY"; marker DETEKT_DEBUG "$DD_SUMMARY"
  marker LINT "$LINT_SUMMARY"; marker UNIT_TEST "$TESTS_SUMMARY"; marker KOTLIN_WARN "$KWARN_SUMMARY"; marker ASSEMBLE_DEBUG "$BUILD_SUMMARY"
  echo ""
  echo "--- ENV_RAW ---"
  cat env-build.txt 2>/dev/null || echo "NOT_VERIFIED"
  echo ""
  echo "--- RINGKASAN ---"
  echo "$DD_SUMMARY"
  echo "$BUILD_SUMMARY"
  echo "$ARCH_SUMMARY"
  echo "$SARIF_SUMMARY"
  echo "$DET_SUMMARY"
  echo "$LINT_SUMMARY"
  echo "$TESTS_SUMMARY"
  echo "$KWARN_SUMMARY"
  echo "Catatan: NOT VERIFIED = alat tidak jalan / laporan tidak ada; BUKAN berarti bersih."
  echo "Catatan: tes perilaku Vidsize baru mencakup CrashLoggerTest (CrashLogger.nonFatal), SocialPresetTest (invarian SocialPreset) dan VideoResizerKalkulasiTest (kalkulasi ukuran/bitrate murni), semuanya JVM murni; selain itu ArchitectureTest = generator laporan ArchUnit. 'Tes unit: LULUS' BUKAN bukti perilaku UI/ekspor/penulisan log di HP terverifikasi."
  if [ "$A_VIOL" != "0" ] || [ "$NEED_ARCH_LOG" = "1" ] || [ "$ARCH_EXIT" != "0" ]; then
    echo ""
    echo "--- ARSITEKTUR (ARCHUNIT) ---"
    cat report-arch.tmp
  fi
  if [ -s report-sarif.tmp ]; then
    echo ""
    echo "--- KUALITAS KODE (SPOTBUGS · SARIF) ---"
    cat report-sarif.tmp
  fi
  if [ -s report-static.tmp ]; then
    echo ""
    echo "--- STATIC ANALYSIS (DETEKT · LINT) ---"
    cat report-static.tmp
  fi
  if [ -s report-tests.tmp ]; then
    echo ""
    echo "--- TES UNIT ---"
    cat report-tests.tmp
  fi
  if [ -s report-kwarn.tmp ]; then
    echo ""
    echo "--- PERINGATAN KOMPILATOR KOTLIN ---"
    cat report-kwarn.tmp
  fi
  cat report-extra.tmp
  echo ""
  cat RIWAYAT_DURASI.md 2>/dev/null || echo "DURASI: NOT VERIFIED"
} | head -c 600000 > laporan-untuk-claude.txt

echo "::notice::$ARCH_SUMMARY · $SARIF_SUMMARY · $DET_SUMMARY · $LINT_SUMMARY · $TESTS_SUMMARY · $KWARN_SUMMARY · $DD_SUMMARY · $BUILD_SUMMARY"
{
  echo "### 🔎 Laporan (non-blocking)"
  echo ""
  echo "- $ARCH_SUMMARY"
  echo "- $SARIF_SUMMARY"
  echo "- $DET_SUMMARY"
  echo "- $LINT_SUMMARY"
  echo "- $TESTS_SUMMARY"
  echo "- $KWARN_SUMMARY"
  echo "- $DD_SUMMARY"
  echo "- $BUILD_SUMMARY"
  echo "- Artifact: \`${ARTIFACT_NAME}\`"
} > banner.md
true
exit 0
