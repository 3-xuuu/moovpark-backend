# Backup and restore runbook (TC-I-08)

## Targets (agreed 25/11/2026)
| Item | Target | Meaning |
|---|---|---|
| RPO | 24 h | Up to one day of data may be lost (daily dump, no WAL archiving). |
| RTO | 4 h | From the decision to restore until the service is back on a restored database. |

To get an RPO below 24 h you need WAL archiving / PITR (managed Postgres, or `archive_command` to a bucket). That is not set up;
this runbook covers the daily-dump level only.

## What runs
| Piece | File | Schedule |
|---|---|---|
| Backup (custom-format dump, checksum, listing check, 30-day retention, optional off-site copy) | `scripts/backup-postgres.sh` | daily 02:15 (`scripts/ops/systemd/moovpark-backup.timer`) |
| Freshness and integrity check, alerts the webhook | `scripts/check-backup-fresh.sh` | hourly (`moovpark-backup-check.timer`), alarm at > 26 h or checksum mismatch or no backup |
| Restore | `scripts/restore-postgres.sh` | manual |

## Install on the DB host
1. Copy `scripts/` to `/opt/moovpark/scripts/` and the units in `scripts/ops/systemd/` to `/etc/systemd/system/`.
2. Create `/etc/moovpark/ops.env` from `moovpark-ops.env.example` (chmod 600). Set `PG*`, `ALERT_WEBHOOK`, and `BACKUP_GCS_URI`
   (a bucket in a different project/region than the VM: a backup that lives only on the DB host dies with the host).
3. `systemctl enable --now moovpark-backup.timer moovpark-backup-check.timer`, then `systemctl start moovpark-backup.service` once and check the log.
4. Confirm the webhook receives a message: temporarily run the check with `MAX_AGE_HOURS=0`.

## Restore (target: well inside the 4 h RTO)
1. Stop the backend (`docker compose stop backend-app`) so nothing writes during the restore.
2. Pick the newest dump (local or `gsutil cp gs://<bucket>/postgres/<file>{,.sha256} .`).
3. Restore into an EMPTY database first: `PGDATABASE=moovpark_restore ... scripts/restore-postgres.sh /path/file.dump`
   (it verifies the checksum, lists the archive, then `pg_restore --clean --if-exists`).
4. Compare row counts of a few key tables (partners, students, invoice_subscriptions, tuition_charges) with the source or with the last known numbers.
5. Point the backend at the restored database (or rename databases), start it, wait for `/actuator/health/readiness` = UP, smoke-test a login.
6. Flyway applies any newer migrations on start; never restore a dump taken by a NEWER schema version onto an older build.

## Drill results
| Date | Where | Result |
|---|---|---|
| 25/11/2026 | QA Postgres 16 (2.0 MB dump), script run in a pgvector/pg16 container | backup ok, checksum verified from a different directory, restore into an empty DB in 10 s, `students` count 1291 = 1291 |
| 25/11/2026 | alert paths | fresh = exit 0; older than limit, empty directory and corrupted dump each post to the webhook and exit 1 |
| 22/11/2026 | earlier drill | pg_dump 38 s, restore 8.4 s, 0 errors, migration idempotent |

Repeat the drill every quarter and after any major schema change; record the date and timings in the table above.

## Not covered yet
- Nothing is deployed from this repo by itself: the units and env file must be installed by whoever operates the VM. Until then TC-I-08 stays open.
- Backups are not encrypted at rest by the script; the bucket should use CMEK/default encryption and restricted IAM.
- No PITR (see Targets).
