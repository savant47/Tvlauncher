#!/usr/bin/env bash
set -euo pipefail

# AsserLauncher CI Watch & Error Extractor
# Relies strictly on runtime `git credential fill` — zero hardcoded tokens or usernames.

REPO="${GITHUB_REPOSITORY:-savant47/asser-launcher}"
COMMIT_SHA="${1:-$(git rev-parse HEAD)}"
MAX_POLLS=60
SLEEP_SECS=10

TOKEN=""
if command -v git >/dev/null 2>&1; then
  CRED_OUT="$(printf "protocol=https\nhost=github.com\n\n" | git credential fill 2>/dev/null || true)"
  TOKEN="$(printf "%s\n" "$CRED_OUT" | sed -n 's/^password=//p' | head -n1)"
fi

AUTH_HEADER=()
if [ -n "$TOKEN" ]; then
  AUTH_HEADER=(-H "Authorization: Bearer ${TOKEN}")
fi

API_BASE="https://api.github.com/repos/${REPO}"
echo "Watching GitHub Actions for ${REPO} @ ${COMMIT_SHA}"

for ((i = 1; i <= MAX_POLLS; i++)); do
  RUNS_JSON="$(curl -fsSL "${AUTH_HEADER[@]}" -H "Accept: application/vnd.github+json" \
    "${API_BASE}/actions/runs?head_sha=${COMMIT_SHA}&per_page=5" 2>/dev/null || true)"

  if [ -z "$RUNS_JSON" ]; then
    echo "Poll ${i}/${MAX_POLLS}: Unable to query runs yet, retrying..."
    sleep "$SLEEP_SECS"
    continue
  fi

  PARSED="$(printf "%s" "$RUNS_JSON" | python3 -c '
import json, sys
data = json.load(sys.stdin)
runs = data.get("workflow_runs", [])
if not runs:
    print("WAITING|0|none")
else:
    r = runs[0]
    status = r.get("status", "unknown")
    conclusion = r.get("conclusion") or "pending"
    rid = r.get("id", 0)
    print(f"{status}|{rid}|{conclusion}")
' 2>/dev/null || echo "WAITING|0|none")"

  STATUS="${PARSED%%|*}"
  REST="${PARSED#*|}"
  RUN_ID="${REST%%|*}"
  CONCLUSION="${REST#*|}"

  echo "Poll ${i}/${MAX_POLLS}: run=${RUN_ID} status=${STATUS} conclusion=${CONCLUSION}"

  if [ "$STATUS" = "completed" ]; then
    if [ "$CONCLUSION" = "success" ]; then
      echo "CI_SUCCESS"
      exit 0
    fi

    echo "CI_FAILURE (conclusion=${CONCLUSION}) — extracting errors..."
    JOBS_JSON="$(curl -fsSL "${AUTH_HEADER[@]}" -H "Accept: application/vnd.github+json" \
      "${API_BASE}/actions/runs/${RUN_ID}/jobs" 2>/dev/null || true)"

    if [ -n "$JOBS_JSON" ]; then
      JOB_IDS="$(printf "%s" "$JOBS_JSON" | python3 -c '
import json, sys
data = json.load(sys.stdin)
for j in data.get("jobs", []):
    if j.get("conclusion") != "success":
        print(j.get("id"))
' 2>/dev/null || true)"

      for JID in $JOB_IDS; do
        echo "--- Failed Job ${JID} ---"
        curl -fsSL "${AUTH_HEADER[@]}" -L \
          "${API_BASE}/actions/jobs/${JID}/logs" 2>/dev/null \
          | grep -E "error:|e: file:///|FAILURE:|What went wrong:|BUILD FAILED|Exception" \
          | tail -n 80 || true
      done
    fi
    exit 1
  fi

  sleep "$SLEEP_SECS"
done

echo "CI_TIMEOUT after ${MAX_POLLS} polls"
exit 2
