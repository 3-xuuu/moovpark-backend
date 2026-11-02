# Executive matrix revenue currency guard

## Problem Statement

The matrix labels all monetary metrics with configured root currency and guards
branch countries. Revenue rows can still contain another currency or NULL.
Current/previous comparisons, overview, and exports can therefore show unsafe
revenue totals. Async provider failures also need to reach business-error advice.

## Goals

Reject ambiguous or mislabeled matrix revenue before its aggregate runs. Keep
existing branch visibility, metric formulas, configured response currency, and
missing-data semantics. Preserve the completed trend guard.

## Out of Scope

Changing the matrix's shared currency, validating receivables/payroll/KPI units,
FX, grouped currency responses, royalty, source-price snapshots, reconciliation,
schema changes, frontend work, and existing cache freshness are separate work.

## Assumptions & Open Questions

- The shared matrix currency stays configured: relabeling only from revenue
  would also relabel receivables without evidence. A known USD ledger under a
  VND matrix therefore requires review rather than being displayed as VND.
- Reuse `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED`, HTTP 400, for this revenue
  evidence failure. Other existing country/role/branch errors remain unchanged.
- Evidence uses the aggregate's entire outer interval, `prevFrom` through `to`,
  inclusively. This conservatively includes fractional seconds in the existing
  gap between previous-period FILTER and current-period start. Date semantics
  and aggregate SQL are not changed by this guard.
- The revenue provider owns an independent read-only REPEATABLE_READ snapshot
  on the async worker. Other providers do not share that snapshot.
- Existing successful matrix cache entries retain their existing as-of behavior;
  this guard runs when the matrix is computed. No error is cached.
- Scope/authorization and existing route validation remain unchanged. No writes,
  external calls, retry effects, expiry, or state transitions are introduced.
- Local git metadata is read-only; changes remain reviewable in the working tree.

Open questions: none within this bounded safety guard.

## User Stories

### P1: Read and export matrix revenue without mixing units

Acceptance Criteria:

1. WHEN evidence contains exactly the configured currency THEN the provider SHALL preserve signed current/previous revenue, delta, branch names, scope, and configured response currency; VND revenue 60 versus 40 SHALL remain 60, 40, and 50 percent.
2. IF evidence contains multiple currencies, any NULL, or a singleton currency different from the matrix currency THEN the provider SHALL throw BusinessException with errorCode EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED before aggregateGrossByBranch.
3. The currency evidence query SHALL retain the aggregate's root, authorized branch list, and inclusive outer interval from prevFrom through to, including previous-period, zero, negative, root-own, and fully reversed rows; other roots, unselected siblings, and outside dates SHALL remain excluded.
4. WHEN evidence and aggregate are empty THEN the provider SHALL return no branch values and the matrix SHALL retain configured VND and named rows with missing revenue cells.
5. WHEN the async revenue worker fails with the currency BusinessException THEN matrix, overview, XLSX, and PDF entry points SHALL expose the same domain error, and HTTP advice SHALL return 400 with the exact errorCode instead of a wrapped 500 or a partial file.
6. IF an async worker fails with a non-business exception THEN the matrix SHALL retain CompletionException and its original cause.
7. The revenue compute entry point SHALL declare readOnly=true, REQUIRES_NEW, and REPEATABLE_READ; existing non-revenue providers, country guard, trend behavior, and export payloads SHALL remain covered by regression tests.
8. The verification SHALL compile all main/test Java, run affected units and actual-query PostgreSQL assertions, attempt Spring integration, and record HTTP/JPA/async-proxy/isolation acceptance as pending if context startup is blocked.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| MATRIXCURRENCY-01 | Revenue evidence and response preservation (AC1–4) | Execute | Verified offline; Spring runtime pending |
| MATRIXCURRENCY-02 | Error propagation and runtime declaration (AC5–8) | Execute | Verified offline; Spring runtime pending |

## Execution Plan

1. Guard RevenueMetricProvider, preserve async BusinessException in
   ExecutiveDashboardServiceImpl, and add focused unit/SQL/Spring tests.
   Reuse existing currencyGroupsForExecutiveTrend and aggregate queries.
   Gate: compile all Java, focused and adjacent units, actual-query SQL, attempted
   integration. Intended commit: `fix(executive): guard matrix revenue currency`.
2. Run an independent spec/assertion review and isolated discrimination sensor;
   update CURRENCY_C11.md and BUSINESS_AUDIT_2026-10-19.md with measured limits.
   Intended commit: `docs(audit): record matrix revenue currency verification`.

## Success Criteria

The matrix, overview, and exports cannot publish revenue in an unverified unit
when freshly computed. Eight criteria receive located proof and an independent
verdict, with runtime limitations explicit. No historical or financial writes.
