#!/usr/bin/env bash
# TC-I-08: automated PostgreSQL backup with checksum + retention.
# Install as a daily cron/timer, e.g. 02:15:
#   15 2 * * * /opt/moovpark/scripts/backup-postgres.sh >> /var/log/moovpark/backup.log 2>&1
set -euo pipefail

: "${PGHOST:?PGHOST required}"
: "${PGPORT:=5432}"
: "${PGDATABASE:?PGDATABASE required}"
: "${PGUSER:?PGUSER required}"
: "${PGPASSWORD:?PGPASSWORD required}"
export PGPASSWORD

BACKUP_DIR="${BACKUP_DIR:-/var/backups/moovpark/postgres}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
FILE="${BACKUP_DIR}/${PGDATABASE}-${STAMP}.dump"

mkdir -p "$BACKUP_DIR"
pg_dump --format=custom --no-owner --no-acl --file="$FILE" "$PGDATABASE"
# Checksum is stored with the BASENAME so it still verifies after the dump is copied to another host or directory.
(cd "$BACKUP_DIR" && sha256sum "$(basename "$FILE")" > "$(basename "$FILE").sha256")

# Verify the archive can be listed before we trust it.
pg_restore --list "$FILE" >/dev/null

# Off-site copy (RPO: a backup that only lives on the DB host is lost together with the host). Optional so local runs
# work; set BACKUP_GCS_URI=gs://<bucket>/postgres to enable. A failed copy fails the job so cron/the freshness check
# alert instead of silently leaving the only copy on this machine.
if [ -n "${BACKUP_GCS_URI:-}" ]; then
  command -v gsutil >/dev/null || { echo "BACKUP_GCS_URI is set but gsutil is not installed" >&2; exit 1; }
  gsutil -q cp "$FILE" "${FILE}.sha256" "${BACKUP_GCS_URI%/}/"
fi

find "$BACKUP_DIR" -type f \( -name '*.dump' -o -name '*.dump.sha256' \) \
  -mtime +"$RETENTION_DAYS" -delete

echo "$(date -u +%FT%TZ) backup ok: $FILE ($(du -h "$FILE" | cut -f1))"
