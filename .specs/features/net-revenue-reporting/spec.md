# C12 phase 1: consistent signed net revenue

## Problem Statement

Executive revenue matrix/trend exclude registration/event reversals while the
revenue summary includes them. Partner contributions exclude additional refund
rows, so the parts do not sum to the summary. Net revenue needs the same signed
ledger basis in every revenue aggregation.

## Goals

- Include every signed ledger source in revenue totals and partner contributions.
- Preserve tenant/visible-branch/date filters, empty data and independent churn.
- Hide payroll ratios when net revenue is zero/negative instead of presenting a negative cost percentage.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Net cash receipts/custody and external refunds | Separate C12 phase; existing custody queries remain unchanged. |
| Earned revenue per taught session | Separate C12/A2-07 phase on priced session lots. |
| Currency snapshots or cross-currency aggregation | C11 prerequisite, not solved by changing reversal filters. |
| UI, fee policy, historical financial edits | Separate product/accounting work. |

## Assumptions & Open Questions

| Decision | Default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Net revenue basis | Sum every signed gross_amount, before commission, in the same scope and period | Existing summary and C12 audit requirement. | Existing audit |
| Refund/reallocation | Negative refunds and transfer OUT participate; credit-funded sales participate as revenue | Revenue recognition differs from collecting new money. | Existing C8 accounting |
| Zero/negative denominator | No current payroll ratio; previous ratio null when nonpositive | A negative ratio misstates operating cost. | Bounded implementation default |
| Compatibility | Keep method/response field names, update their revenue semantics and docs | Avoid API/UI rename in this slice. | Existing API |

Open questions: none within this slice. Broader C11/C12 currency and cash/earned reports remain outside this slice.

## User Stories

### P1: Compare net revenue consistently

Acceptance Criteria:

1. WHEN a period contains 2000000 revenue and a -1 registration reversal THEN executive revenue trend SHALL return 1999999, matching the signed ledger summary.
2. WHEN a visible branch also has event sale/reversal cancelling out, -200000 enrollment refund, transfer OUT/IN cancelling out, 100000 point top-up, paired point redemption/offset cancelling out and 50000 credit-funded tuition THEN matrix/trend/partner breakdown/summary SHALL each total 1949999 for that branch; prior-period 120000 minus 20000 SHALL yield 100000.
3. The queries SHALL retain root, visible branch, date and grouping boundaries, exclude foreign/sibling rows where scoped, and leave no-data branches absent while fully reversed activity returns zero.
4. Reversal/churn counts SHALL remain independent of revenue subtraction. Existing custody/settlement queries SHALL preserve their current filter behavior in this phase.
5. IF current net revenue is zero or negative THEN payroll cost ratio SHALL be absent; IF only previous net revenue is zero/negative THEN the current ratio SHALL remain and its previous value SHALL be null. Positive revenue 1000 and payroll 250 SHALL yield 25 percent.
6. The implementation SHALL preserve existing query signatures except the internal partner breakdown exclusion argument, keep response keys and write no historical financial data.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| NETREV-01 | Signed revenue and unchanged scope (AC1–3,6) | Execute | Verified (local gates; JPA blocked) |
| NETREV-02 | Independent churn/custody and valid ratios (AC4–5) | Execute | Verified (local gates; JPA blocked) |

## Execution Plan

1. Correct revenue aggregate/trend/partner queries and payroll denominator guards. Files: RevenueLedgerRepository, RevenueLedgerServiceImpl, StaffCostRatioMetricProvider. Gate: exact SQL regression fixture from actual annotated queries and focused ratio tests.
2. Add repository integration and offline PostgreSQL evidence, run nearest gates, independent verifier, document phase boundary. Files: ExecutiveTrendRepositoryIT, ratio test, docs and validation report. Gate: compile, focused units, actual annotated SQL in scratch and attempted integration; never label socket-blocked integration as passed.

No migration, data rewrite, commits or deploy. Two atomic deliverables; no formal tasks file.

## Success Criteria

All signed totals and scoped regression assertions pass. Independent verifier
maps assertions and kills isolated query/ratio faults. Cash/currency/earned
limitations remain explicit.

## Verification

Independent [validation.md](validation.md) maps 6/6 criteria; 285-unit regression
and direct annotated-query SQL gates pass. Original SQL failed the exact net
total before the fix. All 15 isolated faults are killed (10 SQL, 5 Java). The
30 selected integration cases cannot start their socket-blocked context; JPA
binding/HTTP/runtime performance remain unverified. No migration/data write.
