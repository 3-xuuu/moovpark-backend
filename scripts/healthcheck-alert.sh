#!/usr/bin/env bash
# TC-I-09: minimal alert channel. Run every 2 minutes from cron/timer:
#   */2 * * * * ALERT_WEBHOOK=... /opt/moovpark/scripts/healthcheck-alert.sh
set -euo pipefail

BACKEND_HEALTH="${BACKEND_HEALTH:-http://127.0.0.1:8080/actuator/health}"
AI_HEALTH="${AI_HEALTH:-http://127.0.0.1:8090/healthz}"
: "${ALERT_WEBHOOK:?ALERT_WEBHOOK required (Slack/Teams/Telegram bridge)}"

check() {
  local name="$1" url="$2"
  local body status
  body="$(curl -fsS --max-time 10 "$url" 2>/dev/null || true)"
  status="$(printf '%s' "$body" | grep -o '"status":"[A-Z]*"' | head -1 || true)"
  if [ -z "$body" ] || { [ -n "$status" ] && [ "$status" != '"status":"UP"' ]; }; then
    local text="[MoovPark] ${name} health check FAILED at $(date -u +%FT%TZ) — ${url} — ${body:-no response}"
    curl -fsS --max-time 10 -X POST -H 'Content-Type: application/json' \
      -d "{\"text\":$(printf '%s' "$text" | python3 -c 'import json,sys; print(json.dumps(sys.stdin.read()))')}" \
      "$ALERT_WEBHOOK" >/dev/null || true
    return 1
  fi
  return 0
}

failed=0
check backend "$BACKEND_HEALTH" || failed=1
check ai "$AI_HEALTH" || failed=1
exit "$failed"
