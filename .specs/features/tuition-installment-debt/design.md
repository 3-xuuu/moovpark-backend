# Tuition installment debt design

**Spec:** `.specs/features/tuition-installment-debt/spec.md`
**Status:** Approved by continued implementation request

## Architecture Overview

Keep `TuitionCharge.totalAmount` as the immutable debt principal. Each confirmed
collection creates an `Invoice` and one append-only `TuitionChargeAllocation`.
Outstanding debt is `totalAmount - SUM(allocation.amount)`. The service locks the
charge before calculating that sum and before creating the receipt.

## Considered Approaches

| Approach | Result |
| --- | --- |
| Append-only allocations to invoices | Selected. Preserves evidence, supports concurrency guards, and keeps one debt identity. |
| Decrease `TuitionCharge.totalAmount` after every payment | Rejected. Destroys original debt and breaks audit history. |
| Create one child `TuitionCharge` per installment | Rejected. User chose arbitrary payments, not a predefined schedule. |

## Code Reuse Analysis

| Component | Location | Use |
| --- | --- | --- |
| Charge row lock | `repositories/TuitionChargeRepository.java` | Serialize outstanding calculations. |
| Manual evidence | `models/ManualPaymentProof.java` and confirmation services | Reuse cash/bank evidence requirements. |
| Invoice custody fields | `models/Invoice.java` | Preserve amount, currency, custodian, method, and bank reference. |
| Mixed-payment DB guards | `V101__mixed_tuition_credit_payments.sql` | Follow deferred constraint and immutability patterns. |
| Money validation | Existing tuition services | Reuse currency precision and normalized request hashing. |

## Components

### TuitionChargeAllocation persistence

- **Purpose:** Bind one confirmed receipt amount to one tuition charge.
- **Location:** `models/TuitionChargeAllocation.java` and a new migration.
- **Rules:** Positive amount, same charge currency and registration scope, unique
  invoice, unique idempotency key per charge, immutable after insert.

### TuitionInstallmentService

- **Purpose:** Validate, lock, deduplicate, create the receipt, allocate it, and close
  the charge only when outstanding reaches zero.
- **Location:** `services/TuitionInstallmentService.java`.
- **Interface:** `collect(chargeId, request, actor)` returns receipt and balance.
- **Dependencies:** Charge repository, allocation repository, existing invoice and
  authorization/evidence services.

### Staff API

- **Purpose:** Record one cash or bank-transfer collection.
- **Location:** existing partner tuition controller area.
- **Contract:** One positive amount, payment evidence, and required idempotency key.
- **Response:** charge id, invoice id, collected amount, paid amount, outstanding
  amount, currency, and charge status.

## Data Model

### tuition_charge_allocations

| Column | Rule |
| --- | --- |
| `id` | Generated primary key. |
| `charge_id` | Required FK to `tuition_charges`. |
| `invoice_id` | Required unique FK to `invoices`. |
| `amount` | Positive receipt amount in charge currency. |
| `currency_code` | Immutable three-letter snapshot equal to charge and invoice. |
| `idempotency_key` | Required; unique within one charge. |
| `request_hash` | Required normalized request fingerprint. |
| `created_by`, `created_at` | Audit evidence. |

Legacy `tuition_charges.invoice_id` remains for old full-payment paths. New installment
receipts use allocations; no inferred backfill runs.

## Error Handling Strategy

| Scenario | Handling | Result |
| --- | --- | --- |
| Invalid or excessive amount | Reject before invoice creation | `TUITION_INSTALLMENT_AMOUNT_INVALID` |
| Changed retry | Reject before invoice creation | `TUITION_INSTALLMENT_REQUEST_CHANGED` |
| Incomplete evidence | Reuse existing validation | Existing evidence error code |
| Concurrent over-collection | Charge lock plus DB guard | One transaction rolls back |
| Cross-scope allocation | Deferred DB validation | Transaction rolls back |

## Risks & Concerns

| Concern | Location | Impact | Mitigation |
| --- | --- | --- | --- |
| Current `invoice_id` assumes one receipt | `models/TuitionCharge.java` | Existing code may treat it as the only payment. | Keep it for legacy full payments; new readers sum allocations explicitly. |
| Receivable queries sum full `total_amount` for every `DUE` charge | `repositories/TuitionChargeRepository.java` | Partial payments would overstate debt. | Update scoped receivable readers to sum outstanding amount in a separate task. |
| Registration confirmation currently closes the charge after one invoice | `services/impl/TuitionChargeServiceImpl.java` | Reusing it would mark partial debt paid. | Add a separate installment service path; do not call full-settlement code. |
| Refund and reversal rules are absent | invoice and allocation lifecycle | Mutable fixes could destroy evidence. | Keep allocations immutable; defer reversals to a separate spec. |

## Tech Decisions

| Decision | Choice | Rationale |
| --- | --- | --- |
| Debt identity | One immutable `TuitionCharge` principal | Keeps original contract and due date. |
| Receipt history | Append-only allocation per confirmed invoice | Gives exact audit trail. |
| Serialization | Pessimistic charge lock | Matches existing webhook/manual lock order. |
| Legacy data | No inferred allocation backfill | One legacy invoice does not prove installment history. |
| First channel | Staff cash/bank only | Existing evidence model is available and gateway behavior stays unchanged. |
