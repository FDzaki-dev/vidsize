#!/usr/bin/env bash
# Panel summary run: status Lulus/Gagal + lini masa, keduanya terlipat. Cetak ke stdout; selalu exit 0.
# Sumber: blok MARKERS di laporan-untuk-claude.txt dan RIWAYAT_DURASI.md. NOT_VERIFIED dihitung Gagal.
set +e
ROWS=""
ket() { sed -n '/^--- RINGKASAN ---$/,$p' laporan-untuk-claude.txt 2>/dev/null | sed -n "s/^$1: //p" | head -n 1 | tr '|' '/'; }
TOTAL=0
BAD=0
while IFS='=' read -r key val; do
  case "$key" in
    ARCHUNIT) name="ArchUnit"; src="ArchUnit" ;;
    SPOTBUGS) name="SpotBugs"; src="SpotBugs" ;;
    DETEKT) name="detekt"; src="detekt" ;;
    DETEKT_DEBUG) name="detektDebug"; src="detektDebug" ;;
    LINT) name="Lint"; src="lintDebug" ;;
    UNIT_TEST) name="Tes unit"; src="Tes unit" ;;
    KOTLIN_WARN) name="Peringatan Kotlin"; src="Peringatan kompilator Kotlin" ;;
    ASSEMBLE_DEBUG) name="Build debug"; src="assembleDebug" ;;
    *) continue ;;
  esac
  TOTAL=$((TOTAL + 1))
  if [ "$val" = "PASS" ]; then st="✅ Lulus"; else st="❌ Gagal"; BAD=$((BAD + 1)); fi
  ROWS="$ROWS| $name | $st | $(ket "$src") |"$'\n'
done < <(sed -n '/^--- MARKERS ---$/,/^$/p' laporan-untuk-claude.txt 2>/dev/null)

if [ "$TOTAL" -gt 0 ] && [ "$BAD" -eq 0 ]; then VERDICT="✅ Lulus"; else VERDICT="❌ Gagal"; fi
echo "## 🔎 Laporan (non-blocking) · $VERDICT"
echo ""
echo "<details>"
echo "<summary><b>Pemeriksaan</b> · $((TOTAL - BAD))/$TOTAL lulus</summary>"
echo ""
echo "| Pemeriksaan | Status | Rincian |"
echo "|:--|:--|:--|"
printf '%s' "$ROWS"
echo ""
echo "</details>"
echo ""
python3 "$(dirname "$0")/temuan.py" panel
echo "<details>"
echo "<summary><b>⏱️ Lini masa</b></summary>"
echo ""
awk '
  match($0, /: [0-9]+ dtk \([a-z_]+\)$/) {
    n++; name[n] = substr($0, 1, RSTART - 1)
    split(substr($0, RSTART + 2), p, " "); sec[n] = p[1] + 0
    ok[n] = (index($0, "(success)") > 0)
    if (sec[n] > max) max = sec[n]
  }
  END {
    if (!n) { print "Durasi tidak tersedia."; exit }
    print "| Job | Durasi | Lini masa | Job selesai |"
    print "|:--|--:|:--|:-:|"
    for (i = 1; i <= n; i++) {
      w = max ? int(sec[i] * 12 / max + 0.5) : 0
      bar = ""
      for (j = 1; j <= 12; j++) bar = bar (j <= w ? "▰" : "▱")
      printf "| %s | %dm %02ds | %s | %s |\n", name[i], int(sec[i] / 60), sec[i] % 60, bar, (ok[i] ? "✅" : "❌")
    }
  }
' RIWAYAT_DURASI.md 2>/dev/null || echo "Durasi tidak tersedia."
echo ""
echo "</details>"
exit 0
