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
sha256sum "$FILE" > "${FILE}.sha256"

# Verify the archive can be listed before we trust it.
pg_restore --list "$FILE" >/dev/null

find "$BACKUP_DIR" -type f \( -name '*.dump' -o -name '*.dump.sha256' \) \
  -mtime +"$RETENTION_DAYS" -delete

echo "$(date -u +%FT%TZ) backup ok: $FILE ($(du -h "$FILE" | cut -f1))"
