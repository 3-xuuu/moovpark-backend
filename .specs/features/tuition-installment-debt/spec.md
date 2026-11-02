# Tuition installment debt specification

## Problem Statement

A tuition charge currently moves directly from `DUE` to `PAID` and points to one
invoice. The system cannot preserve several collections against one debt, calculate
the outstanding amount, or prevent concurrent collections from exceeding the debt.

## Goals

- [x] Record each partial tuition collection as immutable evidence.
- [x] Calculate paid and outstanding amounts from allocated receipts.
- [x] Keep a charge `DUE` until allocations equal its original total.
- [x] Reject overpayment and duplicate collection under concurrency or retry.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Fixed installment schedules | User selected arbitrary payments. |
| Late fees, reminders, or automatic debit | These require separate product rules. |
| Attendance access policy | User selected a separate center policy. |
| Partial gateway capture | Existing gateway flow settles an intent in full. |
| Refunds and chargebacks | They require reversal allocation rules. |

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Payment size | Any positive amount not above outstanding debt | User accepted recommendation. | yes |
| Overpayment | Reject the full request | Silent capping changes payer intent. | user-authorized default |
| First channel | Staff records cash or bank transfer | Existing evidence model supports both without gateway changes. | user-authorized discretion |
| Charge state | Remain `DUE` until fully allocated, then become `PAID` | Existing readers already treat `DUE` as receivable. | user-authorized default |
| Evidence | One confirmed invoice per collection, linked by an immutable allocation | Reuses current custody, currency, and payment evidence. | existing convention |
| Retry | A client-supplied idempotency key identifies one collection request | Network retries must not create a second receipt. | user-authorized default |
| Concurrency | Lock the charge before calculating outstanding debt | Two collectors must not overpay one charge. | existing convention |
| Authorization | Existing staff tuition collection roles remain authoritative | This feature does not broaden financial access. | existing convention |
| Lifecycle | Allocations are append-only in this slice | Refund and reversal rules are out of scope. | user-authorized default |
| Observability | Existing invoice and audit-log evidence remains the operational trail | No external dependency is added. | existing convention |

**Open questions:** none - all resolved or logged above.

## User Stories

### P1: Record a partial collection

**User Story**: As authorized center staff, I want to record part of a tuition debt so
that the remaining debt stays collectible with complete payment evidence.

**Why P1**: This is the smallest complete business slice for multi-payment debt.

**Acceptance Criteria**:

1. WHEN staff records 30,000 VND against a 100,000 VND charge THEN the system SHALL create one confirmed 30,000 VND invoice and one immutable 30,000 VND charge allocation.
2. WHEN the first 30,000 VND allocation commits THEN the system SHALL return paid amount 30,000 VND and outstanding amount 70,000 VND.
3. WHILE outstanding amount is positive the system SHALL keep the charge status `DUE` and leave `paidAt` empty.
4. WHEN allocations reach exactly 100,000 VND THEN the system SHALL set the charge status to `PAID` and set `paidAt`.
5. IF the requested amount is zero, negative, has invalid currency precision, or exceeds outstanding debt THEN the system SHALL reject it without creating an invoice or allocation.
6. IF cash custody evidence or bank-transfer evidence is incomplete THEN the system SHALL reject the request using existing manual-payment evidence rules.

**Independent Test**: Record 30,000 VND and then 70,000 VND; prove one charge moves
from 70,000 VND outstanding to paid without losing either receipt.

### P1: Retry and concurrency safety

**User Story**: As accounting staff, I want retries and simultaneous collections to
remain safe so that one debt cannot be collected twice.

**Why P1**: Duplicate or excess receipts are financial integrity failures.

**Acceptance Criteria**:

1. WHEN the same idempotency key and normalized request are retried THEN the system SHALL return the original receipt without creating another invoice or allocation.
2. IF an existing idempotency key is retried with different amount or evidence THEN the system SHALL reject it with `TUITION_INSTALLMENT_REQUEST_CHANGED`.
3. IF two transactions race to collect more than the same outstanding amount THEN the system SHALL allow at most one transaction to commit.
4. The database SHALL prevent allocated receipt totals from exceeding the charge total.
5. The database SHALL prevent updates or deletes of committed allocations.

**Independent Test**: Race two 70,000 VND requests against 100,000 VND debt after a
30,000 VND receipt; prove only one allocation commits.

## Edge Cases

- IF a charge is not `DUE` THEN the system SHALL reject a new collection.
- IF invoice currency differs from charge currency THEN the system SHALL reject the allocation.
- IF an invoice belongs to another registration, tenant, or charge THEN the system SHALL reject the allocation.
- WHEN legacy `PAID` charges have only `invoice_id` THEN the system SHALL preserve their existing behavior without backfilling invented allocations.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| TID-01 | Record a partial collection | Execute | Persistence, JPA mapping, allocation service and staff API done; HTTP integration test passes. |
| TID-02 | Retry and concurrency safety | Execute | DB uniqueness, service replay and two-transaction race test pass on embedded PostgreSQL. |
| TID-03 | Database integrity | Execute | V121 fixture passes PostgreSQL integration gate. |
| TID-04 | Legacy compatibility | Execute | V121 does not backfill or rewrite legacy charges. |

**Coverage:** 4 total, 4 mapped to execution slices, 0 unmapped.

## Success Criteria

- [x] Two partial receipts settle one charge without mutating its original total.
- [x] Unit and PostgreSQL integration tests cover every acceptance criterion and edge case.
- [x] Existing full-payment behavior remains green.
- [x] Browser trên backend + PostgreSQL thật phủ tiền mặt, chuyển khoản, replay,
  dư nợ cũ và thu đủ. Bằng chứng: `validation.md`.

