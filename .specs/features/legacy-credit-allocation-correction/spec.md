# Legacy Credit Allocation Correction Specification

## Problem Statement

V115 freezes a point wallet when allocation evidence is disputed, but it cannot
record a replacement. Operators need an append-only correction path for wallets
whose evidence has not yet produced tuition-credit migration receipts.

## Goals

- [ ] Record one immutable replacement allocation for the disputed debit.
- [ ] Use the replacement for replay and reopen conversion only when replay is valid.
- [ ] Keep wallets with V96 or V97 receipts frozen.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Correct wallets with V96 or V97 receipts | Requires financial compensation design. |
| Change or delete old reviews | Audit evidence stays immutable. |
| Change point, revenue, or tuition-credit ledgers | This slice only corrects documentary allocation. |
| UI | Backend contract must stabilize first. |

---

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --- | --- | --- | --- |
| Eligible wallet | No V96 or V97 receipt exists for any top-up in the wallet. | User confirmed there is no real data; this is the safest first slice. | y |
| Correction scope | Replace every portion for the disputed debit. | Partial replacement could mix disputed and corrected evidence. | y |
| Correction count | One immutable correction per disputed wallet. | V115 permits one immutable dispute per wallet. | y |
| Authorization | SYSTEM_ADMIN only. | Matches existing legacy-credit operations. | y |
| Remaining dimensions | Rate limits, expiry, external failures, and observability are unchanged. | Operation is internal, transactional, and has no external call. | y |

**Open questions:** none - all resolved or logged above.

---

## User Stories

### P1: Correct disputed allocation

**User Story**: As a system administrator, I want to record corrected allocation evidence so that an unconverted wallet can be reconciled safely.

**Why P1**: V115 otherwise leaves every disputed wallet permanently frozen.

**Acceptance Criteria**:

1. WHEN a SYSTEM_ADMIN submits a complete replacement for the disputed debit THEN the system SHALL append one immutable correction with evidence, reason, actor, and timestamp.
2. WHEN a correction is accepted THEN the system SHALL use its portions instead of the disputed review during paid-point replay.
3. WHEN corrected replay is valid THEN the system SHALL stop reporting `LEGACY_CREDIT_DISPUTED` for new previews and conversions.
4. IF any top-up in the wallet has a V96 or V97 receipt THEN the system SHALL reject correction with `ALLOCATION_CORRECTION_REQUIRES_COMPENSATION`.
5. IF corrected replay is invalid THEN the system SHALL reject correction with `INVALID_ALLOCATION_CORRECTION` and persist nothing.
6. WHEN the same normalized correction is submitted again THEN the system SHALL return the stored correction without adding rows.
7. IF a different correction already exists THEN the system SHALL reject the request with `ALLOCATION_CORRECTION_ALREADY_RECORDED`.
8. The system SHALL keep old allocation reviews, disputes, point entries, revenue entries, and tuition-credit entries unchanged.

**Independent Test**: Create a disputed wallet without receipts, submit replacement portions, and verify replay and preview use the replacement.

## Edge Cases

- IF the request targets a debit other than the disputed debit THEN the system SHALL reject it with `INVALID_ALLOCATION_CORRECTION`.
- IF portions are empty, duplicated, non-positive, cross-wallet, or do not total the debit THEN the system SHALL reject them with `INVALID_ALLOCATION_CORRECTION`.
- IF the review snapshot changed before submission THEN the system SHALL reject correction with `ALLOCATION_SNAPSHOT_CHANGED`.
- WHEN two corrections race for one wallet THEN the system SHALL persist at most one correction.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| LCAC-01 | P1: immutable correction | Execute | Implementing |
| LCAC-02 | P1: effective replay | Execute | Implementing |
| LCAC-03 | P1: receipt guard | Execute | Implementing |
| LCAC-04 | P1: validation and rollback | Execute | Implementing |
| LCAC-05 | P1: idempotency and concurrency | Execute | Implementing |
| LCAC-06 | P1: ledger immutability | Execute | Implementing |

**Coverage:** 6 total, 6 mapped to implementation, 0 unmapped.

## Success Criteria

- [ ] Focused migration, service, and HTTP tests pass.
- [ ] Flyway applies V116 and Hibernate schema validation passes.
- [ ] A verifier mutation proves tests fail if receipt blocking or corrected replay is removed.
