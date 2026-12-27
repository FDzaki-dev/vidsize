#!/usr/bin/env bash
# Cetak nama artifact laporan: VS_report_batch-<B>_run-<N>. B = batch teratas di CHANGELOG.md.
set +e
B=$(sed -n 's/^## Batch \([0-9][0-9]*\).*/\1/p' CHANGELOG.md 2>/dev/null | head -n 1)
echo "VS_report_batch-${B:-NA}_run-${GITHUB_RUN_NUMBER:-0}"
exit 0
