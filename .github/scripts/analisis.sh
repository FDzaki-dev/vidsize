#!/usr/bin/env bash
# Pemakaian: analisis.sh <tes|spotbugs|statis|lint|build>. Hasil dikumpulkan di part/. Selalu exit 0.
set +e
PART="$1"
DEP_PATTERN='Could not (find|resolve|GET)|Received status code 5|Read timed out|Connection reset|was not found in any of the following sources'
run_retry() {
  local log="$1" report="$2" tool="$3"
  shift 3
  local attempt=1
  : > "$log"
  while true; do
    if [ "$attempt" -gt 1 ]; then
      "$@" --refresh-dependencies > "$log.try" 2>&1
    else
      "$@" > "$log.try" 2>&1
    fi
    RETRY_RC=$?
    cat "$log.try" >> "$log"
    if [ "$RETRY_RC" = "0" ] || [ -f "$report" ] || [ "$attempt" -ge 3 ] || ! grep -q -E "$DEP_PATTERN" "$log.try"; then
      break
    fi
    attempt=$((attempt + 1))
    echo "[ULANG] $tool: dependensi gagal diunduh (bukan temuan kode); percobaan $attempt/3 setelah jeda $(( (attempt - 1) * 45 )) dtk dengan --refresh-dependencies" >> "$log"
    sleep $(( (attempt - 1) * 45 ))
  done
  rm -f "$log.try"
  RETRY_ATTEMPTS=$attempt
}
G="--no-daemon --warning-mode all"
mkdir -p part
LOG="gradle-$PART.log"
case "$PART" in
  tes)
    VIDSIZE_ARCH_REPORT=1 gradle testReleaseUnitTest --continue $G --no-build-cache > "$LOG" 2>&1
    RC=$?
    printf 'ARCH_EXIT=%s\nTESTS_EXIT=%s\n' "$RC" "$RC" > part/exit-tes.txt ;;
  spotbugs)
    run_retry "$LOG" app/build/reports/spotbugs/spotbugs.sarif SpotBugs gradle spotbugsRelease -Pvidsize.spotbugs=true $G --no-build-cache
    echo "SPOTBUGS_EXIT=$RETRY_RC" > part/exit-spotbugs.txt ;;
  statis)
    run_retry "$LOG" app/build/reports/detekt/detekt.xml detekt gradle detekt detektDebug --continue $G --no-build-cache
    echo "STATIC_EXIT=$RETRY_RC" > part/exit-statis.txt ;;
  lint)
    run_retry "$LOG" app/build/reports/lint-results-debug.xml lint gradle lintDebug $G --no-build-cache
    echo "LINT_EXIT=$RETRY_RC" > part/exit-lint.txt ;;
  build)
    run_retry "$LOG" app/build/outputs/apk/debug/app-debug.apk assembleDebug gradle assembleDebug $G --no-build-cache
    echo "BUILD_EXIT=$RETRY_RC" > part/exit-build.txt
    {
      echo "runner=${ImageOS:-?} ${ImageVersion:-?}"
      uname -sr
      java -version 2>&1
      gradle --version 2>&1 | grep -v '^$'
    } > part/env-build.txt ;;
  *) echo "Part tidak dikenal: $PART" ;;
esac
cp "$LOG" part/ 2>/dev/null
for d in app/build/reports app/build/test-results; do
  [ -d "$d" ] && mkdir -p "part/$d" && cp -r "$d/." "part/$d/"
done
exit 0
