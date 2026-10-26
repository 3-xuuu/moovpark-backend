# C11: royalty currency evidence

## Problem Statement

Platform fees label invoices, counter keys, and point refunds using the root's
current country. Royalty then sums those amounts into one currency. V104 already
stores transaction currency on invoices and ledger entries.

## Goals

Use transaction evidence for fees and reject totals without one known currency.
Keep existing fee bases, rounding, date queries, eligibility, and frozen periods.

## Out of Scope

FX, grouped royalty periods, source-price migrations, historical reconciliation,
cash-versus-credit fee policy, integer royalty rounding changes, adjustment
correction workflows, frontend, and concurrent royalty writer locking.

## Assumptions & Open Questions

- Continue `audit/sprint1-p0`, the only existing audit branch. Preserve all
  pre-existing working changes. Git metadata is read-only in this environment.
- Invoice.currencyCode and RevenueLedger.currencyCode are authoritative. Counter
  keys have no currency snapshot, so their accrual currency remains NULL even
  when issuePrice is present. No fallback from country or current price config.
- Raw accrual calculation retains all existing amounts, including NULL-currency
  entries. Monetary consumers must validate before summing. `computeAll` validates
  each root separately because its consumers aggregate by root and currency.
- Empty estimates have NULL currency and zero money. Empty persisted drafts keep
  their existing configured currency to satisfy the schema. Existing adjustments
  bind a draft to its stored currency, including adjustments summing to zero.
- A draft without adjustments can adopt the single evidenced currency while
  recomputing all amounts. Closed/collected periods retain their own snapshots.
- Existing transactional boundaries remain; this slice does not claim stronger
  isolation or duplicate-writer protection. Runtime rollback needs integration.
- No new external calls, routes, permissions, expiry, or events.

Open questions: none within this bounded guard.

## User Stories

### P1: Calculate fees and royalty in the evidenced currency

Acceptance Criteria:

1. WHEN invoices or point refunds produce accruals THEN the calculator SHALL preserve their stored currency, amount, date, fee rate, and root scope. A VN root with invoice 100 USD and refund -40 USD SHALL yield 60 USD and fee 3 at 5%. Counter keys SHALL retain their amount and NULL currency; bundled and guest keys SHALL remain excluded.
2. IF accrual evidence contains NULL, blank, or multiple currencies THEN monetary consumers SHALL throw BusinessException with errorCode ROYALTY_CURRENCY_REVIEW_REQUIRED before returning a monetary total. Zero, negative, and net-zero histories SHALL participate. computeAll SHALL validate each eligible root separately and allow different known currencies on different roots.
3. WHEN no royalty period exists THEN the read-only estimate SHALL use the evidenced currency and existing fee/rounding rules without saving a period. An empty estimate SHALL return NULL currency and zero amounts. Branch callers and ineligible centers SHALL retain existing behavior.
4. WHEN creating or refreshing an unadjusted DRAFT THEN recomputation SHALL store the evidenced currency with the existing integer gross and fee formulas. Existing adjustments SHALL prevent changing their stored currency, even when the adjustment sum is zero. Empty drafts SHALL retain stored currency.
5. WHEN a royalty period is CLOSED or COLLECTED THEN reads SHALL retain its stored amounts and currency without recalculating current sources. Collection SHALL preserve the snapshot and existing affiliate behavior. Invalid evidence during refresh, adjustment, or close SHALL prevent a successful save/close; runtime rollback SHALL be tested separately.
6. WHEN royalty currency errors reach existing HTTP advice THEN responses SHALL be HTTP 400 with the exact errorCode. Existing unit regressions SHALL pass, all main/test Java SHALL compile, and Spring integration SHALL be attempted with environment failures explicitly distinguished from assertion results.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| ROYALCURRENCY-01 | Source evidence and guard, AC1–2 | Execute | Verified offline; Spring runtime pending |
| ROYALCURRENCY-02 | Estimates, drafts, snapshots, HTTP, AC3–6 | Execute | Verified offline; Spring runtime pending |

## Execution Plan

1. Add source currencies and the shared single-currency guard to
   PlatformFeeCalculator; apply the guard to royalty estimates and recomputation.
   Files: these three production classes and new focused calculator/service/HTTP
   unit and integration tests. Verify compile, new cases, existing financial
   regressions, and attempted Spring integration. Commit intent:
   `fix(royalty): guard platform fees with source currency evidence`.
2. Run independent spec/assertion and isolated mutation verification; update
   CURRENCY_C11.md, BUSINESS_AUDIT_2026-10-19.md, and validation.md. No push/deploy.
   Commit remains unavailable while git metadata is read-only.

## Success Criteria

Known USD is never relabeled VND. Unknown or mixed evidence cannot produce a
royalty total. Frozen money and all existing fee-base rules remain unchanged.

## Author verification

All main/test sources compile. Focused JUnit: 88 passed. Broad financial and
executive gate: 350 unique cases across 33 classes passed, none skipped.
The 88 are included in 350. Thirteen Spring integration cases fail context
startup before assertions because embedded PostgreSQL cannot open sockets.
No existing test was changed, weakened, deleted, or disabled.

| Criterion | Located assertion and expected outcome |
| --- | --- |
| AC1 | `src/test/java/com/moovpark/moovparkbackend/services/royalty/PlatformFeeCurrencyTest.java:54` asserts USD; :60 asserts base 60; :62 asserts fee 3; :90–93 assert counter NULL/base 70/fee 3.5/isKey true. |
| AC2 | Same file :72–80 and :133–135 assert exact source value and ROYALTY_CURRENCY_REVIEW_REQUIRED; :105–106 assert distinct USD and VND roots remain separate. |
| AC3 | `src/test/java/com/moovpark/moovparkbackend/services/royalty/RoyaltyCurrencyTest.java:69` asserts USD; :70–73 assert 60/3/ESTIMATED and no save; :81–84 assert NULL/zero/no save. Existing SettlementServiceImplTest retains branch and eligibility cases. |
| AC4 | Same royalty file :104–108 asserts new DRAFT USD/60/3/5%; :116–123 asserts refresh/close USD/101/5 and CLOSED metadata; :132–136 rejects zero-sum adjustment mismatch; :156–159 retains empty SGD with adjustment 100 and fee 5. |
| AC5 | Same royalty file :165–168 rejects close/adjustment and retains DRAFT; :178–183 preserves frozen SGD/120/6 with no source read; :191–197 preserves collection USD/100/5/proof and affiliate call. RoyaltyCurrencyIT contains attempted persisted rollback checks; no runtime acceptance credit. |
| AC6 | Same royalty file :206–211 asserts HTTP 200 USD/100/5 and exact HTTP 400 errorCode; :221–226 asserts identical currency errors for refresh/close/adjustment. Compile and integration logs are in the local evidence directory. |

Every new test maps to AC1–6 above. Existing calculator tests retain duplicate
source exclusion and legacy price formulas. Existing settlement tests retain
eligibility/read-only behavior. Existing financial/executive cases cover the
shared consumer surface. Production changes remain limited to three classes;
no migration, source-data rewrite, permission, or unrelated UI change.

Evidence commands and logs are under `/tmp/moovpark-royalty-currency-check`:
`setup.py` (`compile.log`, `main-compile.log`, `test-compile.log`), `run.py`
(`focused.log`), `broad.py` (`broad.log`, `broad-classes.txt`), and
`integration.log`. These local logs are not portable repository artifacts.
