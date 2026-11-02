# Online tuition credit hold specification

## Problem Statement

An online tuition payment cannot debit credit before the gateway confirms the
remainder. It also cannot leave the same credit spendable while checkout is
pending. The system needs an expiring hold tied to one payment intent.

## Goals

- Reserve an explicit tuition-credit amount while an online checkout is pending.
- Charge the gateway only for the positive remainder.
- Convert the hold into immutable credit applications only after verified payment.
- Release the hold without changing the ledger when checkout is cancelled or expires.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Negative credit balances or debt collection | No real affected data exists; compensation needs separate evidence. |
| Partial gateway captures, refunds, or chargebacks | Existing gateway settlement does not model partial captures. |
| Multiple installments | One intent still settles one charge in full. |
| Frontend UI | This slice stabilizes backend contract and financial invariants. |

---

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Credit amount | Parent submits one positive amount smaller than the charge total. | Full-credit payment already has a separate endpoint. | User authorized defaults |
| Hold lifetime | Same `expiresAt` as `TuitionPaymentIntent`. | One expiry source avoids diverging states. | User authorized defaults |
| Late success | Reject automatic settlement after hold release and retain intent for reconciliation. | Credit may have been spent elsewhere after release. | User authorized defaults |
| Cancellation | Mark hold RELEASED when intent becomes CANCELLED. | Ledger remains append-only and unchanged. | User authorized defaults |
| Success | Atomically write credit applications, invoice, charge PAID, intent PAID, and hold CONSUMED. | No partial financial settlement may commit. | User authorized defaults |
| Authorization | Parent or guardian with PAY right may create the mixed intent. | Matches full-credit and charge ownership rules. | Existing convention |
| Rate limits and gateway failures | Keep existing tuition checkout behavior. | This feature changes reservation and settlement only. | Existing convention |
| Observability | Existing intent, webhook, and audit logs remain the operational trail. | No new external integration is added. | Existing convention |

**Open questions:** none; defaults above bound this backend slice.

---

## User Stories

### P1: Reserve credit and open checkout

**User Story**: As a paying guardian, I want to apply credit and pay the exact remainder online so that I can settle one charge without visiting the counter.

**Acceptance Criteria**:

1. WHEN a guardian creates a mixed checkout for a 100.01 USD charge with 30.00 USD credit THEN the system SHALL create one PENDING intent for 70.01 USD and one ACTIVE hold for 30.00 USD.
2. IF the credit amount is nonpositive, equals or exceeds the charge, has invalid currency precision, or exceeds available unheld credit THEN the system SHALL reject the request before creating an intent or gateway checkout.
3. IF the caller does not own the charge and lacks guardian PAY access THEN the system SHALL reject the request before creating a hold.
4. WHILE a hold is ACTIVE the system SHALL exclude its amount from credit available to every other payment.
5. WHEN the same normalized request is retried while its intent is PENDING and unexpired THEN the system SHALL return the original intent without creating another hold or gateway checkout.
6. IF a PENDING mixed intent exists with a different credit amount THEN the system SHALL reject the request with `TUITION_ONLINE_CREDIT_HOLD_MISMATCH`.

**Independent Test**: Create a mixed intent and prove another charge cannot spend the held 30.00 USD.

### P1: Settle or release the hold

**User Story**: As the accounting system, I want verified gateway outcomes to consume or release the exact hold so that credit and cash remain conserved.

**Acceptance Criteria**:

1. WHEN a verified webhook pays the exact 70.01 USD remainder THEN the system SHALL atomically write exactly 30.00 USD of credit applications and mark the charge, invoice, intent, and hold paid or consumed.
2. WHEN the same successful webhook is retried THEN the system SHALL return success without another credit application or invoice.
3. IF the verified amount differs from the intent remainder THEN the system SHALL leave the hold ACTIVE and write no financial settlement.
4. WHEN a PENDING intent is cancelled or expires THEN the system SHALL mark its hold RELEASED without writing a credit application.
5. IF a successful webhook arrives after its hold is RELEASED THEN the system SHALL reject automatic settlement and leave the charge unpaid for manual reconciliation.
6. IF invoice or registration confirmation fails THEN the system SHALL roll back credit applications and keep the hold ACTIVE.
7. The database SHALL prevent ACTIVE holds from exceeding each referenced issuance's unspent amount.
8. The database SHALL keep hold amount, student, tenant, currency, charge, intent, and source credit immutable after creation.

**Independent Test**: Exercise success, retry, cancellation, expiry, late success, and rollback against one held intent.

## Edge Cases

- IF two intents race for the same last credit THEN at most one SHALL create an ACTIVE hold.
- IF an intent or charge belongs to another student, tenant, or currency THEN the system SHALL reject the hold.
- IF a hold references an already consumed or released intent THEN the system SHALL reject another state transition.
- WHEN a legacy intent has no hold THEN existing full-online payment behavior SHALL remain unchanged.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| TCOH-01 | Reserve credit and open checkout | Execute | Done for service/DB. `TuitionCreditHoldServiceTest` (FIFO, replay, mismatch, insufficient) + `TuitionChargeServiceImplTest` (hold path, unknown provider). HTTP checkout not run: needs a live gateway stub. |
| TCOH-02 | Settle or release hold | Execute | Done for service/cleanup. `consume`/replay/late-released/missing-invoice rollback covered; `RegistrationPaymentCleanupTest` proves release on cancel. HTTP webhook not run. |
| TCOH-03 | Concurrency and database integrity | Execute | Partial. `tuition-credit/v119-assert.sql` proves over-hold, cross-scope, part sum, expiry, immutability and one terminal transition. Two intents racing for the last credit is not executed. |
| TCOH-04 | Legacy compatibility | Execute | Done. Existing `applyOnlinePayment_*` tests pass unchanged; an intent without a hold keeps the full-online path. |

**Coverage:** 4 total, 4 mapped to tasks, 0 unmapped.

## Success Criteria

- [x] Focused service tests cover every acceptance criterion and edge case — except the two-intent race.
- [x] PostgreSQL fixtures reject over-holds, cross-scope rows, mutation, and invalid transitions.
- [x] Existing full-online and full-credit payment tests retain their behavior.
- [ ] HTTP integration is attempted; socket-blocked assertions receive no runtime credit.
