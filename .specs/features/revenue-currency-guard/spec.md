# C11: single-currency revenue summary

## Problem Statement

The summary adds ledger amounts without checking their currency and labels the
result using today's partner country. V104 preserves source currency but this
reader still returns an incorrect total for a mixed or unknown-currency period.
The center dashboard also discards the summary currency and uses country.

## Goals

Return existing summaries only when their ledger scope has one known currency.
Reject ambiguous periods rather than publish a misleading amount. Preserve the
existing response fields and finance permissions.

## Out of Scope

Grouped multi-currency responses, historical backfill, FX, settlement,
executive reports, other legacy statistics and frontend changes remain separate.
This change does not complete C11 or cash-movement accounting in C12.

## Assumptions & Open Questions

Open questions: none within this reader guard. A nonempty period with any NULL
currency needs reconciliation. A mixed period needs a future grouped report.
Their HTTP error is intentionally visible, including for historical periods.
Unknown/zero-valued/reversal rows participate in the currency check even when
their net sum is zero. Empty periods have no ledger currency to infer.

## User Stories

### P1: Read a correctly labelled amount

Acceptance Criteria:

1. WHEN a root or branch summary period contains exactly one known ledger currency THEN the existing amount/breakdown/trend/custody/fee behavior SHALL remain, and currencyCode SHALL use that currency even if partner country differs. A USD receipt100 minus reversal40 SHALL yield gross60 and currencyUSD for a VN partner.
2. IF the scope contains multiple currencies or any NULL currency THEN getSummaryForPartner SHALL throw BusinessException with errorCode REVENUE_CURRENCY_REVIEW_REQUIRED before running monetary summary queries. The existing exception advice SHALL expose HTTP400 with that code. Zero-net or zero-amount rows SHALL not bypass the check.
3. Currency grouping SHALL use complexId for root and zoneId for branch, with the same inclusive from/to dates as the summary. It SHALL count all rows, including NULL and negative sources, without scanning unrelated tenants, branches or dates.
4. WHEN the period is empty THEN summary currencyCode SHALL be NULL and monetary totals SHALL remain zero. The center dashboard SHALL use the returned summary currency for nonempty periods and propagate its review error. Its existing country default MAY remain only when the summary has no currency and no activity.
5. The reader SHALL declare a new, read-only REPEATABLE_READ transaction so it does not join a caller's weaker snapshot. This is a configuration obligation; Hibernate/transaction/concurrency behavior SHALL remain unproven until runtime integration can execute. No schema, financial data, route or authorization change SHALL occur.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| REVCURRENCY-01 | Known, unknown, mixed and empty periods (AC1–4) | Execute | Verified (offline; runtime blocked) |
| REVCURRENCY-02 | Snapshot configuration and preservation (AC5) | Execute | Verified (offline; runtime blocked) |

## Execution Plan

1. Add scoped currency-group queries and service unit/SQL regression cases, then guard and label existing summary.
2. Forward the checked currency through the center dashboard; add exact HTTP integration cases using existing test support.
3. Compile, run affected financial regressions and real-query SQL fixtures offline, attempt integration, obtain independent verification and update C11/audit docs.

Files: RevenueLedgerRepository, RevenueLedgerServiceImpl, StatisticsServiceImpl,
focused service tests, RevenueCurrencySummaryIT, currency summary SQL resources,
C11/C12/audit docs and this spec's validation report. Three deliverables; no
separate tasks file. No commit/deploy or production database action.

## Rollout and Rollback

V104 must exist before this binary. Rollback restores only the previous reader
behavior; financial records remain unchanged. An old reader can again mislabel
mixed/unknown history, so retain this guard in a compatibility binary when
possible. No destructive rollback or historical data edit is authorized.

## Success Criteria

Known money keeps its ledger unit. Ambiguous periods fail with the exact code.
Scope/date/NULL behavior is proven against the actual query text. Existing
financial units remain green and runtime limits are reported explicitly.

## Verification

Independent [validation.md](validation.md) maps 5/5 criteria and kills 12/12
isolated faults. All main/test Java compiles; 390 financial/service tests pass,
including exact breakdown, trend, custody, partner contribution and fee payloads.
Real-query PostgreSQL fixtures verify root/branch/date/NULL/zero-net grouping.
No migration or financial write was introduced. The previous 104-migration
gate remains applicable. All 49 selected integration cases fail during context
creation because sockets are forbidden, before assertions; HTTP/JPA and
transaction/concurrency behavior remain unproven. Snapshot isolation is verified
as application configuration only. This is offline acceptance, not release proof.
