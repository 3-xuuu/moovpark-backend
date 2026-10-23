# C12/A2-07 phase 2: posted earned tuition by class

## Problem Statement

Tuition revenue is booked at payment, but managers cannot see the value of
charged education sessions separately. C2 already retains exact FIFO lot prices
and attendance corrections. This slice reports changes in priced consumed
entitlement for one authorized class, without changing any ledger.

## Goals

- Reuse existing FIFO replay for charges, corrections, gifts and transfer lots.
- Separate currencies and show unresolved prices instead of inventing zero revenue.
- Expose a read-only finance endpoint with existing owner/accountant scope.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Net cash/custody, C11 snapshots, tax/accounting certification | Separate audit phases. |
| Root-wide aggregation, exports, charts and UI | One bounded class report first. |
| Restate historical months by scheduled lesson date | This report uses ledger posting dates explicitly. |
| Repair unpriced/orphan history or change charging policies | Report uncertainty; do not rewrite financial data. |

## Assumptions & Open Questions

| Decision | Default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Time basis | Ledger createdAt, dates inclusive; report basis POSTED_SESSION_VALUE | Corrections belong to posting period; no inferred teaching date. | Bounded reporting default |
| Charge types | CONSUME and ABSENCE_CHARGED; reversals reduce earned value | Existing signed entitlement rules determine charged sessions. | Existing C2 contract |
| Debt | Unpriced until a later purchase assigns an exact FIFO unit; recognize that value in the funding posting period | Never guess a future price or silently restate old reports. | Existing replay behavior |
| Missing history | Missing price/card or orphan reversal marks report incomplete | Financial uncertainty must remain visible. | Existing C2 fail-closed convention |
| Currency | One amount per actual lot currency, never sum different currencies | C11/C12 boundary. | Audit requirement |

Open questions: none within the posted-value class slice. Scheduled-date recognition remains a separate report.

## User Stories

### P1: Read the posted value of charged sessions

Acceptance Criteria:

1. WHEN a class has a 10-session 1000000 VND lot followed by a 10-session 3000000 VND top-up and 6 CONSUME sessions in the period THEN the report SHALL return 600000 VND, not an averaged lot price, with chargedSessionChange 6.
2. WHEN an original charged session is reversed in the report period THEN the report SHALL subtract its original exact FIFO unit price and one charged session, even after a later price change; gifts SHALL contribute zero value and a separate freeSessionChange.
3. A whole 3-session 100.00 USD lot SHALL recognize exactly 100.00 USD across three postings with cumulative rounding; VND and USD SHALL appear as separate sorted currency amounts. TRANSFER_OUT, received TRANSFER_IN and FORFEIT SHALL not by themselves recognize earned tuition; later consumption of priced transferred sessions SHALL recognize destination lot value.
4. IF a charge lacks a priced source or card, or an orphan reversal occurs THEN complete SHALL be false and unresolved counts SHALL be explicit. A later 2-session 600000 VND purchase settling one owed session SHALL produce 300000 VND in that purchase posting period while chargedSessionChange is zero and unresolved closing count becomes zero.
5. WHEN reading a period THEN the system SHALL replay all prior rows for that class through the exclusive start of the next day, compare cumulative start/end earned values, and exclude future rows; closed/moved/revoked cards and withdrawn students SHALL not disappear. Histories SHALL be replayed separately by student to prevent mixing orphan card balances.
6. The endpoint GET /api/partner/revenue/classes/{classId}/earned?from=YYYY-MM-DD&to=YYYY-MM-DD SHALL allow the existing finance roles (CENTER/COMPLEX/PARTNER/ACCOUNTANT) and class seller scope. Other tenants/branches, parent/teacher/reception/sales/academic and invalid date ranges SHALL reject before ledger data is returned.
7. Response SHALL include classId/from/to/basis=POSTED_SESSION_VALUE, currency amounts, chargedSessionChange/freeSessionChange, unresolvedSessionsAtStart/unresolvedSessionsAtEnd and complete. Empty priced activity SHALL return empty amounts, zero counts and complete=true; source rows SHALL remain unchanged.
8. Existing C2 valuation/transfer/refund and C8 payment tests SHALL preserve their behavior; no schema/data change or unit-price averaging is allowed.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| EARNED-01 | FIFO earned movements and uncertainty (AC1–5) | Execute | Verified (local gates; HTTP/JPA blocked) |
| EARNED-02 | Authorized report contract and preservation (AC6–8) | Execute | Verified (local gates; HTTP/JPA blocked) |

## Execution Plan

1. Add earned snapshot projection to existing FIFO replay and a scoped class report service. Files: SessionLotAccounting, SessionLedgerRepository, SessionEarnedRevenueService. Gate: exact service/replay unit assertions.
2. Add the finance endpoint and HTTP/scope cases, compile and run nearest regression. Files: SessionEarnedRevenueController, SessionEarnedRevenueIT, focused service tests. Gate: main/test compile, focused units and attempted HTTP integration with honest socket limits.
3. Independent verification and audit documentation. Files: validation.md and C12/audit docs. Gate: independent fault sensor and requirement mapping; no runtime claim without running assertions.

No migration, historical writes, commits or deploy. Three ordered deliverables; no formal tasks file.

## Success Criteria

Exact FIFO money/counts, date and access boundaries are demonstrated by tests.
An independent verifier checks output fields and isolated behavior faults.
Socket-blocked HTTP/JPA integration remains explicitly unproven.

## Verification

Independent [validation.md](validation.md) maps 8/8 criteria. All main/test
Java compiles,297 financial/unit regressions pass, independent baseline24/24
passes, and all10 isolated financial faults are killed. All33 selected
integration cases (including3 earned-report cases) fail before assertions
because socket creation is denied. HTTP/JPA binding/access integration and
runtime report performance remain unverified; no merge/deploy claim.
