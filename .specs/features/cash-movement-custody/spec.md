# C12: cash movement and custody by evidence

## Problem Statement

The shared custody queries sum `revenue_ledger.gross_amount`. C8 writes tuition
revenue when existing credit pays a charge or session top-up. Those entries add
to custody even though no new money arrived. A mixed tuition receipt also adds
its reused credit to the cash total. The current ledger has no structured cash
movement field, so a reader cannot safely distinguish those portions from
ordinary receipts using source type and amount alone.

## Goals

- Record signed cash movement separately from recognized revenue for new entries.
- Make revenue and live settlement use the same evidenced custody amount.
- Preserve original custodian, posting period, currency, and frozen settlement snapshots.
- Stop on legacy rows whose cash meaning cannot be proved from stored evidence.

## Out of Scope

| Feature | Reason |
| --- | --- |
| FX conversion or summing mixed currencies | C11 requires source-currency review. |
| Backfilling uncertain historic cash | Credit attribution is not recoverable from gross alone. |
| Changing tuition credit balances or past invoices | Custody is a read model, not a payment correction. |
| Recomputing closed settlements | Closed periods retain their stored snapshots. |

## Assumptions & Open Questions

| Decision | Chosen default | Evidence | Confirmed? |
| --- | --- | --- | --- |
| Cash basis | Positive only for money newly received; negative only for verified external payouts | `docs/REVENUE_C12.md` cases | Audit plan |
| Credit reuse | Cash movement zero at the application entry | C8 registration and top-up writers | Source |
| Legacy unknown | Report review required; never substitute `gross_amount` | C11 unknown-currency precedent | Source |
| Settlement | Live periods use shared custody query; closed periods keep snapshots | `SettlementServiceImpl` | Source |

Open questions: none for the new-entry writer slice. Historic classification
requires transaction evidence; records without it remain review required.

## User Stories

### P1: Reconcile new money and held money

Acceptance Criteria:

1. WHEN a 100.01 USD registration charge uses 30 USD credit and 70.01 USD CASH THEN revenue SHALL total 100.01 USD and cash movement SHALL total 70.01 USD at the cash collector.
2. WHEN a 100 USD session top-up uses only tuition credit THEN revenue SHALL total 100 USD and cash movement SHALL be zero at all custodians.
3. WHEN an enrollment exit grants 400,000 VND tuition credit THEN recognized revenue SHALL decrease by 400,000 VND and cash movement SHALL remain zero.
4. WHEN a linked enrollment exit records an outside refund of 400,000 VND THEN revenue and cash movement SHALL each decrease by 400,000 VND at the original custodian in the posting period.
5. WHEN verified legacy point CREDIT converts to tuition credit THEN point revenue SHALL reverse and cash movement SHALL remain zero.
6. WHEN a new ordinary receipt has no reused credit THEN cash movement SHALL equal its actual collected amount, with the original custodian and currency.
7. IF a legacy row has no independent cash evidence THEN a live custody reader SHALL report review required instead of treating gross revenue as new cash or zero.
8. WHEN revenue summary and live settlement read the same branch and period THEN both SHALL use the same cash classification and return matching custody groups.
9. WHEN a settlement period is CLOSED THEN the system SHALL continue returning its stored snapshot without recomputing historical custody.
10. The system SHALL preserve signed net revenue reports, tuition credit balances, source revenue links, and original financial rows.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| CASHCUSTODY-01 | P1 cash evidence and writers (AC1–6,10) | Execute | Planned |
| CASHCUSTODY-02 | P1 shared readers and legacy review (AC7–9) | Execute | Planned |

V108 writer slice (2026-10-26): AC1–2 and the ordinary registration/top-up
portion of AC6 are implemented for new rows. Focused Java tests pass 39/39.
Other writers, legacy classification, custody readers and PostgreSQL/Flyway
verification remain open; the feature is not validated or complete.

Next writer slice (2026-10-26): AC3–4 and transfer reuse/new-money cases now
write explicit cash movement. Four focused Java classes pass 50/50 tests.
Remaining writer sources, legacy classification and shared readers are open.

Reader slice (2026-10-26): AC7–9 are implemented. Both custody queries sum cash
movement, count unclassified credit-capable legacy rows and the readers stop with
`CUSTODY_CASH_REVIEW_REQUIRED`; V109 classifies only roots that never held tuition credit.
`CustodyExternalRefundIT`, `RevenueLedgerSchemaIT`, `CashMovementBackfillMigrationIT` and
`RevenueSourceTypeCashTest` run against real PostgreSQL/Flyway and pass. Historic rows of
roots with tuition credit remain review required by design; no production data was changed.

## Execution Plan

1. Add nullable structured cash movement and immutable write rules to new ledger entries; prove writer amounts for mixed credit, full credit, top-up, outside refund and ordinary receipt.
2. Classify existing rows only through independent invoice, credit and exit evidence. Keep unprovable rows marked for review; do not update their amounts in bulk.
3. Make both shared custody queries sum cash movement and fail on unclassified rows. Keep revenue queries on signed gross and closed settlements on snapshots.
4. Prove actual PostgreSQL predicates and unit outcomes; run Spring/Flyway/HTTP integration when socket access is available. Record the runtime limit if unavailable.

No production data changes or deployment are included in this worktree slice.

## Success Criteria

All ten acceptance criteria have executable assertions. For new rows, cash
movement matches source evidence. For historic rows, the reader either has
evidence or returns review required. Both custody consumers agree, and closed
snapshots do not change.
