#!/usr/bin/env bash
# TC-I-08: alert when the newest verified backup is older than the RPO allows. Run hourly from cron/timer:
#   0 * * * * BACKUP_DIR=/var/backups/moovpark/postgres ALERT_WEBHOOK=... /opt/moovpark/scripts/check-backup-fresh.sh
# RPO target is 24 h and the job runs daily, so MAX_AGE_HOURS=26 leaves a 2 h margin for a slow run.
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/var/backups/moovpark/postgres}"
MAX_AGE_HOURS="${MAX_AGE_HOURS:-26}"
: "${ALERT_WEBHOOK:?ALERT_WEBHOOK required (Slack/Teams/Telegram bridge)}"

newest="$(find "$BACKUP_DIR" -maxdepth 1 -type f -name '*.dump' -printf '%T@ %p\n' 2>/dev/null | sort -n | tail -1 || true)"
now="$(date +%s)"
problem=""
if [ -z "$newest" ]; then
  problem="no backup found in ${BACKUP_DIR}"
else
  ts="${newest%% *}"; file="${newest#* }"
  age_h=$(( (now - ${ts%.*}) / 3600 ))
  if [ "$age_h" -ge "$MAX_AGE_HOURS" ]; then
    problem="newest backup ${file} is ${age_h} h old (limit ${MAX_AGE_HOURS} h)"
  elif [ -f "${file}.sha256" ] && ! (cd "$(dirname "$file")" && sha256sum -c --status "$(basename "$file").sha256"); then
    problem="checksum mismatch for ${file}"
  fi
fi

if [ -n "$problem" ]; then
  text="[MoovPark] DB backup check FAILED at $(date -u +%FT%TZ): ${problem}"
  curl -fsS --max-time 10 -X POST -H 'Content-Type: application/json' \
    -d "{\"text\":$(printf '%s' "$text" | python3 -c 'import json,sys; print(json.dumps(sys.stdin.read()))')}" \
    "$ALERT_WEBHOOK" >/dev/null || true
  echo "$text" >&2
  exit 1
fi
echo "$(date -u +%FT%TZ) backup fresh: ${file} (${age_h} h old)"
