# C12/A11-04: external refunds reduce custody

## Problem Statement

Custody queries exclude every ENROLLMENT_REFUND. This includes externally
refunded money that has actually left its custodian. Revenue and settlement
views share these queries, so both overstate held cash for known outside refunds.

## Goals

- Include signed ENROLLMENT_REFUND rows only when their linked exit outcome is REFUNDED_OUTSIDE.
- Preserve credit/unknown-outcome and logical cancellation treatment.
- Fix both root and branch views centrally without editing financial history.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Full cash-movement ledger and reused-credit custody | Later C12 phase; gross recognition is still not cash collection. |
| Currency snapshots, settlement policy or closed-period recalculation | Separate C11/C12 work. |
| Historical outcome repair or new refund API | Existing exit evidence is authoritative. |

## Assumptions & Open Questions

| Decision | Default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Known cash refund | ENROLLMENT_REFUND linked by sourceRefId to exit with REFUNDED_OUTSIDE | Existing exit service separates credit and outside outcomes. | Audit A11-04 |
| Unknown history | Continue existing exclusion if exit is missing or outcome is unknown/credit | Never infer an outside payout from a negative revenue amount. | Preservation default |
| Readers | Both revenue custody and live settlement use the same repository predicates | Prevent screen-specific disagreement. | Existing callers |

Open questions: none within the outside-refund correction.

## User Stories

### P1: Reconcile cash held after an outside refund

Acceptance Criteria:

1. WHEN a seller collects 1000 and refunds 400 outside with matching exit evidence THEN root custody and branch custody SHALL each report 600 at the original custodian.
2. IF the same history also includes -200 TUITION_CREDIT, -50 WALLET_CREDIT, -30 orphan/unknown-outcome refund and logical registration/event reversals THEN these SHALL preserve their current exclusion and custody SHALL remain 600.
3. WHEN a period contains only the externally refunded 400 and the receipt was earlier THEN custody SHALL report -400 in that posting period, without altering earlier records.
4. The queries SHALL preserve root/branch/custodian/date boundaries, include unknown-custodian buckets, and never include an unrelated source merely because sourceRefId collides with an exit ID.
5. Revenue summary, contributions, churn and posted-session reports SHALL retain their existing behavior; frozen settlement periods SHALL continue using snapshots. Query methods/signatures and excluded-type callers SHALL remain compatible.
6. No migration, financial data rewrite or refund initiation SHALL occur. Missing evidence SHALL not be relabelled as a verified payout.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| CUSTODYREFUND-01 | Known payout classification and bounds (AC1–4) | Execute | Verified (local gates; JPA blocked) |
| CUSTODYREFUND-02 | Shared readers and preservation (AC5–6) | Execute | Verified (local gates; JPA blocked) |

## Execution Plan

1. Reproduce against actual root/branch query annotations; add linked-exit payout predicates and repository regression cases. Files: RevenueLedgerRepository, revenue custody fixture/assert resources, RevenueNetReportingIT. Gate: before/after PostgreSQL query proof and Java compilation.
2. Run nearest financial regressions, independent verifier and docs. Files: C12/audit docs and validation.md. Gate: independent query fault sensor and assertion map, attempted JPA integration with honest socket limits.

No migration/commit/deploy; two ordered deliverables, no formal tasks file.

## Success Criteria

Known outside refunds reduce held money in both shared custody queries; unknown
and noncash rows keep existing treatment. Independent faults are detected.
HTTP/JPA and settlement runtime claims remain unproven while sockets are blocked.

## Verification

Independent [validation.md](validation.md) maps 6/6 criteria and kills 11/11
valid query faults. All main/test Java compiles; 327 regression units pass,
including 25 independently rechecked settlement cases. Actual-query PostgreSQL
fixtures fail before the fix and pass after it; prior C12 six-query proof also
passes. All 38 selected integration cases fail before assertions from socket
restrictions. JPA/API/live-settlement behavior and performance remain runtime
unverified. No migration or historical write was made.
