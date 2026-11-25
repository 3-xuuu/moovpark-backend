# Monitoring and alerting runbook (TC-I-09)

## Signals available
| Signal | Where | Notes |
|---|---|---|
| Liveness / readiness | `/actuator/health`, `/actuator/health/readiness` | public, status only |
| Correlation ID | `X-Request-Id` response header, `[%X{requestId}]` in every log line | a client-supplied id is echoed |
| Logs | `backend_logs` volume, `moovpark-backend.log`, 30 days / 2 GB, plus `docker logs` (10 MB x 3) | survive container recreate |
| Metrics | `/actuator/prometheus` (JVM, Hikari, HTTP, process) | needs a Bearer token on the main port, so a scraper cannot use it there (see below) |
| Alert channel | Slack/Teams/Telegram incoming webhook (`ALERT_WEBHOOK`) | used by the scripts below |

## Alerts that work without Prometheus (install these first)
| What | Script | Schedule |
|---|---|---|
| Backend or AI health down | `scripts/healthcheck-alert.sh` | every 2 min (`moovpark-healthcheck.timer`) |
| DB backup missing, stale (> 26 h) or corrupted | `scripts/check-backup-fresh.sh` | hourly (`moovpark-backup-check.timer`) |

Both were exercised on 25/11/2026 against a local webhook: healthy = exit 0 and no message, unreachable backend = one message and exit 1.

## Metrics for Prometheus (opt-in, needs a deploy decision)
The scraper needs a JWT-free path. The app supports a dedicated management port: set both
`MANAGEMENT_SERVER_PORT=8081` and `MANAGEMENT_SERVER_ADDRESS=<bind address>` on the backend.
Then `/actuator/**` on that port (only that port) needs no token; the main port is unchanged (prometheus still 401, API still protected).
Verified on QA: port 18081 -> `/actuator/prometheus` 200 with 122 metric families, port 18080 -> 401, `/api/*` on the management port -> 401.

WARNING when you turn it on:
- `/actuator/health` MOVES to the management port too (the main port answers 404 for it). Update the Docker `HEALTHCHECK`, the compose probes and
  `BACKEND_HEALTH` in `ops.env` to `http://127.0.0.1:8081/actuator/health` in the same change.
- Inside the container the address must be `0.0.0.0` for the host to reach it: restrict exposure by publishing it only to the host loopback
  (`ports: ["127.0.0.1:8081:8081"]`), never `8081:8081`.

Alert rules: `scripts/ops/prometheus-alerts.yml` (backend down, 5xx rate > 5%, Hikari pending > 0, heap > 90%). They were only syntax-checked;
tune the thresholds after a week of real data. Route `severity=page` to the same Slack webhook through Alertmanager.

## Triage
1. Health alert: `docker compose ps`, `docker logs --tail 200 moovpark-backend`, check `/actuator/health/readiness` and the DB container.
2. Use the `X-Request-Id` from the failing response to find the request in `moovpark-backend.log`.
3. Pool starvation (`hikaricp_connections_pending > 0` or timeouts): look for long transactions (bulk attendance, notifications) and the `notif-after-commit` threads.

## Not covered yet
- Nothing is installed by this repo: the timers, env file and webhook must be set up on the VM. Until then TC-I-09 stays open.
- No uptime check from outside the VM (a VM outage also stops the scripts); add an external HTTP monitor on the public health URL.
