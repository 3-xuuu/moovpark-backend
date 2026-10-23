# LESSONS - auto-maintained by scripts/lessons.py

> Machine-owned. Do NOT hand-edit. Changes are overwritten on the next `lessons.py` write.
> Canonical state lives in `.specs/lessons.json`. Edit lessons only via the script.
> promote_threshold=2 distinct features · window_days=45 · quarantine_threshold=2

## Confirmed (load these at Specify/Design)

Corroborated across multiple features. Safe to apply as guidance.

_none_

## Candidates (under observation - do NOT load as guidance yet)

Seen once or not yet corroborated. Tracked, not trusted.

### L-001 - Check both OLD and NEW membership when UPDATE can move rows into an immutable financial settlement; verify with an unrelated pre-existing row after draining INSERT constraints.
- signal: `ac_gap` · recurrence: 1 feature(s) · scope: `database-triggers` · harmful: 0
- features: tuition-credit-mixed
- evidence: .specs/features/tuition-credit-mixed/validation.md:80 (database-triggers)
- last seen: 2026-10-22T13:51:23Z

### L-002 - When a migration replaces a shared ledger trigger, rerun identity and budget discrimination tests after the replacement; earlier-version fixture passes do not cover the new trigger.
- signal: `surviving_mutant` · recurrence: 1 feature(s) · scope: `database-triggers` · harmful: 0
- features: tuition-credit-transfer
- evidence: .specs/features/tuition-credit-transfer/validation.md (database-triggers)
- last seen: 2026-10-22T23:03:23Z

### L-003 - For a guard rejecting either of two independent fields, test each field alone as well as both so an OR-to-AND regression cannot survive.
- signal: `surviving_mutant` · recurrence: 1 feature(s) · scope: `request-validation` · harmful: 0
- features: tuition-credit-transfer
- evidence: .specs/features/tuition-credit-transfer/validation.md (request-validation)
- last seen: 2026-10-22T23:03:24Z

## Quarantined (failed when applied - ignore)

A confirmed lesson that recurred alongside failure. Kept for the maintainer to review.

_none_
