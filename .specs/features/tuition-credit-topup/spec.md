# Tuition credit for approved session top-ups

## Problem Statement

C8 credit pays registration charges but cannot yet buy additional sessions on an
existing education pass. This slice pays an approved top-up request entirely
from the student's tuition credit and records its actual acquisition price.

## Goals

- Settle the approved amount and approved session count atomically from credit.
- Reuse FIFO allocation, money custodians and session-lot accounting.
- Preserve existing cash, bank, online, mixed-charge and legacy credit flows.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Mixed top-up or gateway credit reservations | Separate slice; no new cash is collected here. |
| Reconcile a request with an external payment record | Existing links/proofs may represent money already in flight. |
| UI, transfer price differences and C12 reports | Separate audit roadmap items. |
| Rewrite existing approved prices or historical records | Approval is the existing pricing contract. |

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Scope | Continue C8 after V101 with full-credit approved top-ups | User authorized continuing the audit implementation. | Prior authorization |
| Parent permission | PAY on the request's student, including delegated guardians | Reuse C8's guardian boundary rather than the primary parent shortcut. | Existing convention |
| Staff permission | Student and seller scope plus financial confirmation | Reuse registration credit permission rules. | Existing convention |
| Price | Whole approved total in its snapshotted currency; client sends only request ID | Prevent price/session overrides and untracked partial spending. | Existing approval contract |
| External history | Reject if any intent or proof exists, regardless of status | No gateway cancellation/reconciliation proof exists in this slice; never guess whether money arrived. | Conservative implementation default |
| Ordering | Lock request, credit account, then card; read class/enrollment after card lock | Share the credit spend lock and serialize with attendance/withdrawal on the card. | Existing lock conventions |
| Preservation | Add nullable source links; no backfill or balance changes on migration | Existing financial records retain their meaning. | Existing migration rule |

Open questions: none within this bounded backend slice.

## User Stories

### P1: Pay for an approved top-up with tuition credit

Acceptance Criteria:

1. WHEN an authorized guardian pays an APPROVED request for 5 sessions at 100.01 USD THEN the system SHALL debit exactly 100.01 USD, add exactly 5 sessions to total and remaining card balances, and mark the request PAID with one confirmed TUITION_CREDIT invoice.
2. IF the caller lacks PAY or tenant/student/seller scope or staff finance permission THEN the system SHALL reject before financial or session writes, including on replay.
3. IF the request is not APPROVED, lacks positive approved sessions/amount, uses an invalid minor-unit amount, or the card is revoked/non-session/mismatched or its enrollment/class is inactive/closed/cancelling THEN the system SHALL reject without spending credit or adding sessions.
4. IF the approved currency has insufficient credit THEN the system SHALL reject without changing the request, card, invoice or session ledger.
5. WHEN credit funds a top-up THEN the system SHALL preserve each issuance's source revenue and custodian, record total MOOVPASS_TOPUP revenue equal to the approved amount, and price the new PURCHASE lot with the same amount and currency.
6. WHEN the same credit-paid request is replayed THEN the system SHALL return its existing invoice without another credit debit, session addition, lot or revenue entry, even if the card later moves or is revoked.
7. IF a request is already paid by another method THEN the system SHALL reject the credit payment with TOPUP_ALREADY_PAID.
8. IF any external payment intent or manual proof exists for the request THEN the system SHALL reject credit payment with TOPUP_EXTERNAL_PAYMENT_HISTORY; concurrent creation of such a record and credit settlement SHALL serialize on the request and never both commit.
9. IF any invoice, lot, revenue or request write fails THEN the system SHALL roll back the entire settlement.
10. The database SHALL enforce issuance budget across charge and top-up debits, one top-up/source allocation, matching student/root/currency/card/amount/sessions/PAID receipt and lot, and immutable settled credit records against both OLD and NEW UPDATE membership.
11. The system SHALL preserve full-credit/mixed registration charge and old online/manual top-up behavior; later withdrawals SHALL recognize the priced TOPUP_ lot and its new revenue funding, while whole-registration cancellation SHALL reject a pass funded by a confirmed credit top-up.
12. WHEN a zero/negative remaining card balance receives approved sessions THEN the system SHALL add sessions to the actual locked balance, preserving existing debt instead of resetting it. Existing online, manual and direct staff top-up writers SHALL also lock the card before reading its balance so concurrent payment methods cannot overwrite the credit top-up's sessions.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| TOPUPCREDIT-01 | Authorization, settlement, validation and replay (AC1–4,6–7,12) | Execute | Verified (local gates; integration blocked) |
| TOPUPCREDIT-02 | Funding, lots, transaction and compatibility (AC5,9,11) | Execute | Verified (local gates; integration blocked) |
| TOPUPCREDIT-03 | SQL conservation, immutable data and external writers (AC8,10) | Execute | Verified (local gates; integration blocked) |

## Execution Plan

1. Add dedicated credit top-up service/controller and nullable ledger/invoice links with repository accessors. Files: TuitionCreditTopUpService/Controller, TuitionCreditEntry, Invoice and the relevant repositories. Gate: unit tests and complete Java main/test compilation.
2. Add V102 source kinds, budget/conservation/immutability and external-writer request guards. Files: V102 migration and tuition-credit/v102 fixture/assert resources. Gate: all migration SQL and fresh PostgreSQL offline fixture assertions, including OLD/NEW mutation regression and V101 compatibility.
3. Add HTTP, transaction/concurrency and refund integration cases; run focused regression and independent verification; update C8/audit docs. Gate: unit suite, attempted integration with honest runtime limits, independent sensor and report.

No commit or deployment is included while workspace .git is read-only. Formal
tasks are skipped because these are three ordered steps for one backend slice.

## Success Criteria

- Unit and SQL tests demonstrate the exact money/session outcomes and rejection cases.
- An independent verifier checks source-anchored assertions and isolated behavior faults.
- HTTP, rollback and concurrency guarantees are not reported as empirically proven if integration cannot start in the socket-restricted environment.

## Verification

Independent [validation.md](validation.md) maps all 12 criteria and kills 15/15
valid behavior faults (11 Java, 4 SQL). Focused 259-unit gate and 102-file SQL
gate pass. The 18 integration cases cannot start their context because socket
creation is denied. HTTP, transaction rollback, withdrawal and concurrent
execution remain runtime-unverified; this is not merge/deploy approval.

## Compatibility follow-up: point-funded top-up locking

The later audit found another top-up writer, `PointMoovPassPayService`:
its ownership read populates JPA's request cache before the locking query, and
its card update used an unlocked read. The payment transaction now refreshes
the locked request before checking APPROVED, then rechecks ownership and locks the card before wallet
redemption. Order is request → card → wallet; quote behavior and paid-point
pricing/receipt remain unchanged. This is a preservation fix for AC11/AC12.

Acceptance additions: a waiting points payment must observe another method's
PAID state and reject before spending; 8 approved sessions must add to locked
-2 debt as 6 remaining/18 total; a wallet failure must not add sessions or
receipt; quote/ownership checks keep their prior read-only behavior. Five
focused tests cover these requirements, including ownership changed while waiting. Independent follow-up verification passes five focused cases and 9/9 compiled
faults (including refreshed ownership), with 302/302 regression units passing.
The 36 selected integration cases still fail before assertions from socket
restrictions. Earlier V102 evidence remains historical rather than a runtime
concurrency or rollback certification.
