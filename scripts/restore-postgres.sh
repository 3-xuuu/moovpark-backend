#!/usr/bin/env bash
# TC-I-08: restore a verified custom-format dump into an empty database.
# Usage: PGDATABASE=moovpark_restore PGHOST=... ./restore-postgres.sh /path/file.dump
set -euo pipefail

: "${PGHOST:?PGHOST required}"
: "${PGPORT:=5432}"
: "${PGDATABASE:?PGDATABASE required}"
: "${PGUSER:?PGUSER required}"
: "${PGPASSWORD:?PGPASSWORD required}"
export PGPASSWORD

FILE="${1:?usage: restore-postgres.sh <backup.dump>}"
[ -f "$FILE" ] || { echo "backup not found: $FILE" >&2; exit 1; }

if [ -f "${FILE}.sha256" ]; then
  (cd "$(dirname "$FILE")" && sha256sum -c "$(basename "$FILE").sha256")
fi

pg_restore --list "$FILE" >/dev/null
pg_restore --clean --if-exists --no-owner --no-acl --dbname="$PGDATABASE" "$FILE"
echo "restore ok: $FILE -> $PGDATABASE"
