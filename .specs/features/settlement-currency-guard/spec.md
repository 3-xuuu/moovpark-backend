# C11: currency guard for branch settlements

## Problem Statement

Branch settlements sum currencies together and label money using partner
country. V104 already preserves ledger currency. Closed settlements also store
their own currency, but the reader currently ignores it.

## Goals

Use ledger currency for open settlements and stored currency for closed ones.
Reject reports whose amounts cannot share one known unit. Preserve existing
amounts, snapshots, custody rules, and finance permissions.

## Out of Scope

Grouped responses, FX, historical reconciliation, royalty estimates,
executive statistics, cash-versus-credit accounting, frontend changes,
concurrent duplicate-close locking, and schema migrations remain separate.

## Assumptions & Open Questions

- Apply the existing C11 summary guard policy to branch settlements. Mixed or
  unknown evidence returns HTTP 400, using SETTLEMENT_CURRENCY_REVIEW_REQUIRED.
- A root report combines live branch evidence, root-own sales, and stored
  currencies for frozen branches. Live rows of frozen branches and excluded
  self-operated zones do not determine the report currency.
- Frozen currencies are historical evidence, not a claim that old snapshots
  were independently reconciled. No historical amount or currency is rewritten.
- An empty open report has NULL currency. Closing an empty branch still stores
  its configured root currency for its zero snapshot, preserving existing API
  behavior and the non-null schema. A zero snapshot participates in later root
  report checks using its stored currency.
- Close/settle return a root report. If that report cannot have one currency,
  the existing transaction rolls back the write; no partial success is claimed.
- Auth, input validation, status transitions, and date semantics stay unchanged.
  The three entry points use independent REPEATABLE_READ transactions. Runtime
  isolation/rollback remains unproven until Spring integration tests execute.
- Remaining implicit dimensions are N/A: no external calls, expiry, or new
  events are introduced. Open questions: none within this bounded guard.

## User Stories

### P1: Read and freeze settlements in their evidenced currency

Acceptance Criteria:

1. WHEN an open branch has one known currency THEN the report SHALL use that ledger currency even on a VN partner. Gross 100 USD with commission 7 and root custody 100 SHALL retain net transfer 93 and currency USD.
2. IF relevant evidence includes multiple currencies or NULL THEN the service SHALL throw BusinessException with errorCode SETTLEMENT_CURRENCY_REVIEW_REQUIRED before returning or freezing money. The exception advice SHALL return HTTP 400 with that code, including zero and negative rows.
3. WHEN a branch period is frozen THEN the branch report SHALL use stored currency and amounts without reading live ledger currency. A root report SHALL validate the currencies of its frozen rows together with live unclosed branches and root-own sales, excluding live evidence for frozen branches and self-operated zones.
4. WHEN closing a nonempty known-currency branch THEN the saved snapshot SHALL use its ledger currency. WHEN reading an empty open period THEN currency SHALL be NULL and amounts zero. WHEN closing an empty branch THEN the zero snapshot SHALL retain the configured root currency.
5. The currency queries SHALL retain complex/zone scope, inclusive period bounds, NULL groups, and negative/zero rows. The root query SHALL group separately by zone and currency so frozen branches can be excluded without hiding root-own sales.
6. The getBranchSettlement, closePeriod, and markSettled methods SHALL declare REQUIRES_NEW and REPEATABLE_READ, with readOnly true only for the reader. Existing scope/status checks and frozen money SHALL remain unchanged; an incompatible returned root report SHALL roll back a close/settle transaction.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| SETCURRENCY-01 | Evidence and snapshot units, AC1–4 | Execute | Verified offline; runtime blocked |
| SETCURRENCY-02 | Scope, configuration, preservation, AC5–6 | Execute | Verified offline; runtime blocked |

## Execution Plan

1. Add the root per-zone currency query and settlement guard with focused unit,
   SQL, and HTTP integration regressions. Gate: Java compilation, affected
   units, actual-query offline SQL, and attempted runtime integration.
2. Obtain independent spec/assertion and mutation review, then update C11 and
   audit progress with measured results and limitations.

Files: RevenueLedgerRepository, SettlementServiceImpl, new focused settlement
tests, settlement SQL fixtures, CURRENCY_C11.md, BUSINESS_AUDIT_2026-10-19.md,
and this feature's spec/validation. No separate tasks file. Implementation
commit: `68c48706` (`fix(settlement): guard ledger and snapshot currencies`).
The final verification report and progress updates have a separate docs commit.
No push or deployment.

## Success Criteria

USD stays USD through reporting and snapshot creation. Mixed/unknown evidence
cannot produce a single monetary total. Frozen data stays authoritative.
Tests retain existing settlement behavior and document runtime limitations.

## Verification

Independent final gate: all main/test Java sources compile with cached
dependencies.
226 unit cases across 20 classes pass, including 21 new currency cases and
25 existing settlement cases. Actual-query PostgreSQL 16.15 offline assertions
pass. The integration attempt discovers 27 cases but fails context creation
because socket creation is forbidden. None reached assertions. Independent
review maps 6/6 criteria to assertions and kills 19/19 isolated financial
mutations (13 Java, 6 SQL); real source hashes and porcelain remain unchanged.
See [validation.md](validation.md).
These are offline results, not runtime or release qualification.
