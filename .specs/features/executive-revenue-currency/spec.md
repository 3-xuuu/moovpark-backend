# C11: executive revenue trend currency

## Problem Statement

The executive revenue trend sums signed ledger values but labels them using
root country. It can present USD as VND or combine multiple units in one chart.
Its branch selection already enforces visible scope; currency checks must use
that same selected scope and date range.

## Goals

Preserve signed revenue series while returning their evidenced ledger unit.
Reject mixed or unknown units before reading monetary trend aggregates.
Keep existing authorization, buckets, ordering, and non-revenue trend behavior.

## Out of Scope

Branch matrix, overview, exports, payroll ratios, receivable reports, royalty,
grouped multi-currency charts, FX, source-price snapshots, and historical data
reconciliation remain separate C11/C12 work. No schema or frontend change.

## Assumptions & Open Questions

- Apply the established C11 one-currency guard to `metric=REVENUE` at
  `GET /api/executive/trend`. Mixed or unknown evidence returns HTTP 400 with
  `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED`.
- Currency evidence includes all selected rows, including zero, negative,
  and fully reversed history. Empty revenue scopes have no currency.
- A chart has one response currency; selecting USD and VND branches together
  therefore requires review even if each individual series is homogeneous.
- The guard checks only authorized selected branches and the exact requested
  range. `COALESCE(zone_id, complex_id)` includes root-own sales when root is
  selected. CENTER headquarters exclusion and COMPLEX venue inclusion stay
  governed by existing `operationalBranchIds` rules.
- The reader declares an independent read-only REPEATABLE_READ transaction.
  Runtime isolation, Hibernate binding, and HTTP remain unproven until their
  integration tests execute. No new caching, state, or writes are introduced.
- Unsupported metric/branch validation and defaults remain unchanged. The
  existing behavior of an explicit empty branch-id list is outside this fix.
- Remaining implicit dimensions are N/A: this is a read-only report without
  external calls, retry effects, state transitions, or expiry.

Open questions: none within this bounded currency guard.

## User Stories

### P1: Read selected revenue trends in the correct unit

Acceptance Criteria:

1. WHEN selected revenue evidence has exactly one known currency THEN the response SHALL use that code, independent of root country. A VN root with USD sale 100 and reversal -40 SHALL return USD and a monthly value of 60, preserving selected series order, names, buckets, and empty series.
2. IF selected evidence has multiple codes or any NULL code THEN the service SHALL throw BusinessException with errorCode EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED before calling revenueTrend. Exception advice SHALL expose HTTP 400 and that exact code, including NULL-only, known-plus-NULL, zero and fully reversed history.
3. The currency query SHALL filter by both rootId and the authorized selected branchIds using COALESCE(zone_id, complex_id), with the same inclusive start/end instants as revenueTrend. Other roots, invisible or unselected siblings, root-own sales when root is not selected, and outside dates SHALL not affect the currency.
4. WHEN selected revenue evidence is empty THEN response currencyCode SHALL be NULL and selected series SHALL retain their names and empty point lists.
5. WHEN a trend metric is not REVENUE THEN existing source, bucket, arithmetic, and configured response currency SHALL remain unchanged without running the new currency query. For a VN root, satisfaction 4.5 SHALL remain 4.5, five confirmed enrollments minus two reversals SHALL remain three, and approved payroll 50 divided by revenue 200 SHALL remain 25 percent with month buckets. Unsupported metrics and out-of-scope branch requests SHALL retain existing errors before revenue access.
6. The getTrend entry point SHALL declare readOnly=true, REQUIRES_NEW, and REPEATABLE_READ. Existing source/status/role rules SHALL remain unchanged and no financial records SHALL be written. Runtime HTTP/JPA/isolation acceptance SHALL remain pending if the integration context cannot start.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| EXECURRENCY-01 | Evidence, amounts, and scope (AC1–4) | Execute | Offline proof passed; HTTP/JPA pending |
| EXECURRENCY-02 | Other metrics and snapshot configuration (AC5–6) | Execute | Unit proof passed; runtime isolation pending |

## Execution Plan

1. Add the selected-scope currency query, service guard, and focused unit/SQL/HTTP
   regressions. Gate: compile all Java, affected units, actual-query PostgreSQL
   assertions, and attempted Spring integration. Commit:
   `fix(executive): guard revenue trend currency evidence`.
2. Obtain independent spec/assertion and mutation review, then update C11/audit
   docs and this feature's validation report. Commit:
   `docs(audit): record executive revenue currency verification`.

Files: RevenueLedgerRepository, ExecutiveDashboardServiceImpl, new focused unit
and integration tests, revenue SQL fixtures, CURRENCY_C11.md,
BUSINESS_AUDIT_2026-10-19.md, and this feature's spec/validation. Two deliverables;
no separate tasks file. No push, deployment, or production database action.

## Success Criteria

Known revenue preserves its unit and signed values. Ambiguous evidence cannot
reach aggregates. Scope, dates, other metrics, and existing financial behavior
retain regression proof. Independent review records exact offline/runtime limits.
