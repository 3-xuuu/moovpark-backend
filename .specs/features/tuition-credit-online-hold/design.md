# Online tuition credit hold design

**Spec**: `.specs/features/tuition-credit-online-hold/spec.md`
**Status**: Approved by continued implementation request

## Architecture Overview

The existing tuition checkout remains the gateway boundary. A new hold service
allocates credit before checkout, stores immutable source portions, and later
consumes or releases them inside the caller's transaction.

```mermaid
flowchart LR
    Parent --> Charge[TuitionChargeServiceImpl]
    Charge --> Intent[TuitionPaymentIntent]
    Charge --> Hold[TuitionCreditHoldService]
    Hold --> Account[TuitionCreditAccount lock]
    Hold --> HoldDB[(hold header and parts)]
    Charge --> Gateway[Existing tuition gateway]
    Gateway --> Webhook[applyOnlinePayment]
    Webhook --> Hold
    Hold --> Ledger[(tuition_credit_ledger)]
    Webhook --> Invoice[confirmChargePaymentMixed]
```

## Code Reuse Analysis

| Component | Location | Use |
| --- | --- | --- |
| Credit allocation | `services/TuitionCreditService.java` | Reuse FIFO meaning and issuance accounting. |
| Student account lock | `repositories/TuitionCreditAccountRepository.java` | Serialize holds and spends across charges. |
| Online checkout | `services/impl/TuitionChargeServiceImpl.java` | Keep gateway resolution, amount conversion, and webhook entry point. |
| Mixed invoice | `services/RegistrationService.java` | Record online remainder plus credit snapshot in one invoice. |
| Cleanup | `services/RegistrationPaymentCleanup.java` | Release holds when pending intents are cancelled. |
| Reservation pattern | `services/quota/AiCreditTopUpWalletService.java` | Reuse ACTIVE/SETTLED/RELEASED lifecycle, not its mutable grant balance. |

## Components

### V119 persistence

- **Purpose**: Store one hold per intent and immutable FIFO portions.
- **Location**: `src/main/resources/db/migration/V119__tuition_credit_online_holds.sql`
- **Tables**: `tuition_credit_holds`, `tuition_credit_hold_parts`.
- **State**: `ACTIVE`, `CONSUMED`, `RELEASED`.
- **Guard**: deferred checks bind intent, charge, student, root, currency, expiry, portions, and issuance capacity.

### TuitionCreditHoldService

- **Purpose**: Reserve, consume, release, and read holds.
- **Location**: `src/main/java/com/moovpark/moovparkbackend/services/TuitionCreditHoldService.java`
- **Interfaces**:
  - `reserve(intent, charge, student, amount, actor)` stores FIFO portions.
  - `consume(intent, charge, actor)` writes `CHARGE_APPLICATION` rows and marks CONSUMED.
  - `release(intentId)` marks ACTIVE hold RELEASED.
  - `current(intentId)` returns the hold snapshot.
  - `activeHeldByCreditEntry(root, student, currency)` returns unexpired reserved amounts per issuance.
- **Dependencies**: account, credit-entry, student, and JDBC repositories.

### Availability with holds

`TuitionCreditService.allocate(ledger, currency, amount, held)` subtracts per-issuance ACTIVE holds
before choosing FIFO portions. `TuitionCreditPaymentService` passes the map from
`activeHeldByCreditEntry` into both `quote()` and `applyCredit()`, so a counter payment can never
spend credit that a pending online checkout has already reserved.

### Mixed checkout contract

- **Purpose**: Accept a positive credit amount and create a gateway intent for the remainder.
- **Locations**: `TuitionChargeService`, `TuitionChargeServiceImpl`, `AppTuitionChargeController`.
- **Contract**: `POST /api/app/tuition-charges/{id}/mixed-payment-intent?parentId=...` with `{creditAmount}`.
- **Response**: existing `PaymentIntentResponse`.

### Settlement and cleanup

- **Purpose**: Consume the hold on exact verified payment; release it on cancellation.
- **Locations**: `TuitionChargeServiceImpl`, `RegistrationPaymentCleanup`.
- **Legacy path**: intent without a hold keeps existing full-online settlement.

## Data Models

### tuition_credit_holds

| Column | Rule |
| --- | --- |
| `intent_id` | Primary key and FK to `tuition_payment_intents` |
| `charge_id` | FK to the DUE charge |
| `root_tenant_id`, `student_id`, `currency_code` | Immutable scope snapshot |
| `amount` | Positive credit amount, smaller than charge total |
| `request_hash` | Normalized replay identity |
| `status` | ACTIVE, CONSUMED, RELEASED |
| `expires_at`, `actor_user_id`, timestamps | Audit and lifecycle evidence |

### tuition_credit_hold_parts

| Column | Rule |
| --- | --- |
| `intent_id`, `credit_entry_id` | Composite primary key |
| `amount` | Positive portion from one issuance |

## Error Handling Strategy

| Scenario | Handling | Result |
| --- | --- | --- |
| Invalid or excessive credit | Reject before intent creation | `TUITION_ONLINE_CREDIT_AMOUNT` |
| Different active request | Reject replay | `TUITION_ONLINE_CREDIT_HOLD_MISMATCH` |
| Insufficient unheld credit | Reject before gateway call | `TUITION_CREDIT_INSUFFICIENT` |
| Webhook amount mismatch | Keep ACTIVE | Existing `false` result |
| Released hold receives late success | Reject automatic apply | `false`; existing unapplied-payment path handles evidence |
| Confirmation failure | Transaction rollback | Hold stays ACTIVE |

## Lock Order

1. Checkout creation: charge, tuition-credit account, credit ledger reads, intent/hold writes.
2. Webhook: intent, charge, tuition-credit account, hold, registration.
3. Full-credit and manual mixed paths retain charge, account, registration.

The account row serializes every spend or hold for one student. The database
also locks referenced issuance rows when validating hold parts.

## Risks & Concerns

| Concern | Location | Impact | Mitigation |
| --- | --- | --- | --- |
| Gateway call occurs inside the checkout transaction | `TuitionChargeServiceImpl.createPaymentIntentForParent` | Long DB locks already exist on current path. | Preserve current behavior in this slice; do not introduce a second transaction pattern. |
| Cleanup has no hold dependency today | `RegistrationPaymentCleanup.cancelPendingIntents` | Cancelled intents could strand credit. | Release each hold before saving cancellation. |
| Gradle cannot start in sandbox | build gate | Runtime proof unavailable locally. | Run direct SQL/unit harness where possible and report zero runtime credit for blocked suites. |
| Current branch contains unrelated CRM work | Git working tree | Accidental commit contamination. | Stage only feature-owned paths; never alter CRM files. |

## Tech Decisions

| Decision | Choice | Rationale |
| --- | --- | --- |
| Hold representation | Separate immutable header and parts | Preserves source-level custody and avoids changing ledger before payment. |
| Availability | Ledger applications plus ACTIVE hold parts | One calculation covers held and spent amounts. |
| Expiry | Intent expiry is authoritative | Prevents divergent clocks. |
| Late webhook | Reject automatic settlement | Released credit may no longer be available. |
| Legacy intent | No hold means existing full-online path | Nullable expansion preserves old data and behavior. |
