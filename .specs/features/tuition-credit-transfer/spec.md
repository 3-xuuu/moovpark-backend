# Tuition credit for positive class-transfer differences

## Problem Statement

A5-04 can collect a positive transfer difference in cash/bank but cannot use an
existing student tuition-credit balance. This C8 slice pays the whole positive
difference with credit through the current staff transfer contract.

## Goals

- Pay the immutable quote's positive difference with FIFO student credit.
- Retain original custodians and price the transferred lots at destination value.
- Preserve manual transfers, cheaper-transfer issuance and cancellation choices.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Mixed credit/new money, gateway or parent transfer confirmation | Separate payment and enrollment contracts. |
| UI, C12 reports, historical repair | Separate audit work. |
| New pricing or credit issuance policy | Existing quote and approved signed terms remain authoritative. |

## Assumptions & Open Questions

| Decision | Default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Authorization | Current staff enrollment/delegation scope plus payment-confirmation permission, including credit replay | Financial spending needs current permission. | Existing C8 boundary |
| Client contract | Existing transfer endpoint, paymentMethod TUITION_CREDIT; no bank index/reference | Amount comes only from fresh quote. | Prior authorization to continue C8 |
| Lock order | Credit account before ordered classes, cards and enrollment; refresh locked cards before quote | Avoid account/card inversion with credit top-up. | Existing locks |
| Storage | Nullable applied_transfer_id, distinct from positive issuance transfer_id | Preserve every old row and append-only semantics. | Additive migration |
| Replay | Same quote and credit method returns existing settlement; changing between credit/manual rejects | No additional spend or misleading receipt. | Financial consistency |

Open questions: none within this slice.

## User Stories

### P1: Use existing credit to move to a more expensive class

Acceptance Criteria:

1. WHEN an authorized staff caller confirms an 8-session transfer from 800000 VND to 1600000 VND with TUITION_CREDIT THEN the system SHALL debit exactly 800000 VND and issue one confirmed credit invoice for that difference, without collecting new cash.
2. IF payment-confirmation permission is absent, student/account/root/class scope mismatches, credit is insufficient, currency differs, quote is stale, or card/enrollment/destination guards fail THEN the system SHALL reject without committed money, session or enrollment changes.
3. WHEN credit pays the difference THEN each debit SHALL retain its issuance/source/custodian and target transfer; destination transfer revenue SHALL combine 800000 VND carried funding and 800000 VND credit funding under their actual custodians, while destination lots SHALL retain exactly 8 sessions valued at 1600000 VND and signed source terms.
4. WHEN the settled quote is replayed THEN the system SHALL return its transfer/invoice without spending or moving again, checking current financial permission; switching between credit and manual payment SHALL reject with TRANSFER_PAYMENT_MISMATCH.
5. IF credit payment carries bank evidence or the quote difference is zero/negative THEN the system SHALL reject with TRANSFER_CREDIT_EVIDENCE_INVALID or TRANSFER_CREDIT_NOT_REQUIRED and never issue a credit debit.
6. IF any receipt, debit, revenue, lot or enrollment write fails THEN the entire transaction SHALL roll back. Concurrent credit spends SHALL share the same account lock; class/card locks SHALL follow it, and the locked card state SHALL determine the quote.
7. The database SHALL enforce total difference debit, source budget shared with charge/top-up applications, exact matching student/root/currency/credit receipt and transfer link, and immutable settled transfer/receipt/lots including OLD and NEW UPDATE membership. Existing append-only credit protection SHALL remain.
8. The system SHALL preserve cash/bank transfer and cheaper-transfer credit issuance, full-credit/mixed charges and credit top-ups. A later withdrawal from the destination SHALL recognize its carried and applied-credit revenue; replay after withdrawal SHALL never restore transferred sessions.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| TRANSFERCREDIT-01 | Staff settlement, validations and replay (AC1–2,4–5) | Execute | Verified (local gates; integration blocked) |
| TRANSFERCREDIT-02 | Funding, locks, lots and compatibility (AC3,6,8) | Execute | Verified (local gates; integration blocked) |
| TRANSFERCREDIT-03 | SQL preservation and conservation (AC7) | Execute | Verified (local gates; integration blocked) |

## Execution Plan

1. Extend transfer service, ledger model/repository and revenue funding API. Files: EnrollmentTransferService, TuitionCreditEntry/Repository, RevenueLedgerService/Impl. Gate: exact service/revenue regression unit tests and Java compilation.
2. Add V103 nullable debit target, conservation/budget and immutable settlement triggers. Files: V103 migration and v103 fixture/assert resources. Gate: existing V101/V102 plus V103 fixtures and all migration SQL in fresh PostgreSQL scratch.
3. Add HTTP/replay/withdrawal/rollback/concurrency coverage; independent verification and audit docs. Files: EnrollmentTransferIT, TuitionCreditMigrationIT, docs and validation report. Gate: focused units, attempted integration and independent fault sensor; qualify socket-blocked runtime claims.

No commits/deployment or destructive schema contraction. Formal tasks skipped:
three ordered deliverables for one bounded backend slice.

## Success Criteria

Exact financial/session assertions and SQL fixtures pass. Independent verifier
maps each criterion and runs isolated plausible faults. Runtime transaction and
concurrency claims remain qualified when integration cannot start.

## Verification

Independent [validation.md](validation.md) traces 8/8 criteria. The 268-unit
baseline passes; strengthened exact-code/evidence assertions pass in 28
focused rechecks. All 103 migration files and V101/V102/V103 SQL assertions
pass offline. Final fault sensor kills 20/20 faults (13 Java, 7 SQL), after
closing two test discrimination gaps. All 24 selected integration cases fail
before assertions because socket creation is denied. HTTP, transaction
rollback, concurrent execution and withdrawal remain runtime-unverified.
