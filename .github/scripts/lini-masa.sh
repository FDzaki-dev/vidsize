#!/usr/bin/env bash
# Telemetri: tulis durasi job run ini ke RIWAYAT_DURASI.md (butuh GH_TOKEN). Selalu exit 0.
set +e
{
  echo "--- DURASI JOB (run #${GITHUB_RUN_NUMBER}) ---"
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID/jobs?per_page=100" \
    --jq '.jobs[] | select(.completed_at != null) | "\(.name): \((.completed_at|fromdate) - (.started_at|fromdate)) dtk (\(.conclusion))"' \
    || echo "NOT VERIFIED"
} > RIWAYAT_DURASI.md
exit 0
