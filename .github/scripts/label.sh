#!/usr/bin/env bash
# Cetak nama artifact: VS_<jenis>_batch-<B>_run-<N> (jenis: report bawaan, log = build gagal). B = batch teratas di CHANGELOG.md.
set +e
B=$(sed -n 's/^## Batch \([0-9][0-9]*\).*/\1/p' CHANGELOG.md 2>/dev/null | head -n 1)
echo "VS_${1:-report}_batch-${B:-NA}_run-${GITHUB_RUN_NUMBER:-0}"
exit 0
