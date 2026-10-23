# Mixed tuition credit payment specification

## Problem Statement

C8 currently requires enough tuition credit for the whole charge. A family with
30 USD credit cannot use it toward a 100.01 USD charge and pay 70.01 USD at the
counter. This slice settles an existing DUE registration charge atomically using
credit plus a manually confirmed cash or bank payment.

## Goals

- Apply a chosen positive credit amount and collect the exact positive remainder.
- Preserve original custodians for credit and the receiving node for new money.
- Preserve the existing full-credit APIs and issued financial records.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Parent self-confirmation or online mixed payments | New money requires staff confirmation; gateway reservations are a separate slice. |
| Persisted unpaid installments | This slice pays the entire charge in one transaction. |
| Top-ups, transfer differences, legacy CREDIT corrections | Separate entries in the audit roadmap. |
| UI and complete C12 reporting | Backend slice; mixed receipt split is exposed for future readers. |

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Scope | Follow the C8 mixed-payment item after Q13 | User requested continued implementation of the audit roadmap. | Prior authorization |
| Collector | Caller tenant node; bank ownership follows BankAccountService | Reuses the transfer payment rules and financial permission checks. | Existing convention |
| Request | creditAmount, collectedAmount, paymentMethod, bankAccountIndex, paymentReference | Explicit collectedAmount prevents silently accepting a changed remainder. | Implementation default |
| Retry | Same charge and normalized request returns the existing receipt; changed request is rejected | Avoid double debit and attributing different evidence to an old settlement. | Implementation default |
| Representation | CASH/BANK_TRANSFER plus credit amount, charge link and request hash on invoice | Avoid a new enum that old readers cannot deserialize. | Implementation default |
| Compatibility | Nullable additions; no backfill; retain schema/settlements on rollback | Existing full-credit receipts and legacy data stay intact. | Existing migration rule |

Open questions: none; defaults above bound this backend slice.

## User Stories

### P1: Settle a charge at the counter

A finance-authorized tenant staff member applies credit and confirms the money
already received without changing the charge's price or currency.

Acceptance Criteria:

1. WHEN staff settles 100.01 USD with 30 USD credit and 70.01 USD collected THEN the system SHALL debit exactly 30 USD and mark the charge PAID with one invoice for 100.01 USD.
2. IF the caller is a parent, outside the charge/student scope, or lacks financial confirmation permission THEN the system SHALL reject the mixed request before any credit debit or registration confirmation.
3. IF either component is nonpositive, not representable in the charge currency, or their sum differs from the charge total THEN the system SHALL reject the request without writing credit or confirming registration.
4. IF credit in the charge currency is insufficient THEN the system SHALL reject the request without confirming registration.
5. WHEN a bank payment is confirmed THEN the system SHALL require an active receiving account and a nonblank reference of at most 200 characters, snapshot the account, and retain its actual custodian.
6. WHEN credit and cash are recognized THEN the system SHALL record credit revenue at original custodians and new-money revenue at the collector, totalling exactly the invoice amount.
7. WHEN the same paid charge and normalized mixed request are replayed THEN the system SHALL return the original invoice without another credit debit or confirmation.
8. IF a replay differs from the recorded mixed request THEN the system SHALL reject it with TUITION_MIXED_PAYMENT_MISMATCH.
9. IF registration confirmation fails THEN the system SHALL roll back all credit applications and leave the charge unpaid.
10. The system SHALL serialize credit spends through the existing charge/account locks and reject reuse of a bank reference for mixed payments at the same custodian.
11. The database SHALL reject a mixed receipt whose credit applications, charge linkage, currency, total or final PAID linkage do not match its snapshot.
12. The system SHALL block whole-registration cancellation for any confirmed invoice backed by tuition credit, including mixed receipts.
13. The system SHALL preserve the existing full-credit endpoint behavior without requiring a mixed request.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| MIXED-01 | P1: payment, amounts, failures and retry (AC1–4,7–10,13) | Validation | Verified |
| MIXED-02 | P1: bank evidence and revenue (AC5–6,12) | Validation | Verified |
| MIXED-03 | P1: SQL conservation and compatibility (AC11) | Validation | Verified |

Verified here covers the local unit/SQL gates and independent review in
[validation.md](validation.md), including explicit integration runtime limits.
Persisted service rollback, HTTP authorization and concurrent spending still
require the authored integration suites to run in a socket-enabled environment.
This status does not certify release readiness or completion of all C8 work.

## Execution Plan

1. Implement the mixed settlement endpoint and registration/revenue path: payment controller/service, RegistrationService, RegistrationServiceImpl, RevenueLedgerServiceImpl, Invoice and InvoiceRepository. Gate: focused unit tests and main/test compilation.
2. Add V101 nullable invoice snapshots, deferred conservation and immutable settlement guards; add SQL fixtures. Gate: PostgreSQL offline assertions and compatibility fixtures.
3. Add API/rollback/concurrency integration cases, run focused regression, and update C8/audit docs. Gate: unit suite, attempted integration suite, independent verification with all runtime limits reported.

No local commit is included while the workspace permission profile marks .git read-only. The implementation and validation artifacts remain reviewable in the working tree.

## Success Criteria

- Unit tests demonstrate the concrete split, authorization, input failures, retries and original custodian preservation.
- SQL fixtures reject invalid mixed receipts and preserve legacy full-credit receipts.
- Runtime integration limitations are reported without claiming HTTP or concurrency assertions passed.
