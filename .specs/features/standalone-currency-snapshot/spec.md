# C11: standalone pass issue currency

## Problem Statement

Counter passes snapshot issue price without its currency. The royalty guard
therefore rejects them. The price configuration already has a currency, but
new issuance currently assigns session-lot currency from partner country.

## Goals

Snapshot the selected price configuration's currency on new counter passes.
Use that evidence for the new purchase lot, revenue, and fee accrual. Preserve
all prices, quantities, commissions, custody, and authorization rules.

## Out of Scope

Historical reconciliation/backfill, event/manual registration prices, FX,
frontend and DTO expansion, source price formula changes, invoice creation,
and changing the legacy SessionPurchasePricing.atPurchase fallback. New
standalone generation uses the explicit priced-lot overload instead.

## Assumptions & Open Questions

- Continue the existing audit/sprint1-p0 working tree and preserve other edits.
- Add nullable issue_currency_code VARCHAR(3). Existing keys and old binaries
  leave NULL. NULL remains unknown; neither country nor current configuration
  repairs an old key. No destructive schema contraction.
- Snapshot the same selected CenterKeyConfig as issuePrice. Normalize casing
  with Locale.ROOT. A paid new key without a valid three-letter currency fails
  before persistence using STANDALONE_CURRENCY_REQUIRED. Free keys may retain
  NULL; any non-NULL snapshot must be three ASCII uppercase letters.
- Reuse the explicit recordPurchase amount/currency overload, so new standalone
  purchases cannot read partner country. Existing legacy helper callers and
  their test expectations remain unchanged and are not historical evidence.
- Preserve nullable evidence for legacy revenue and royalty. A known key code
  is used only with its issuePrice snapshot; config fallback remains unknown.
- V105 prevents changing the issue currency, including NULL transitions. Normal
  balance, revocation, and other key updates stay allowed. Price immutability
  and source/price correction workflows are outside this currency-only slice.
- Expand schema before starting the new binary. Old binaries can still create
  NULL keys but do not have the new royalty evidence guard; pause financial
  writes during rollout and retain V104-compatible reversal writers on rollback.
- Existing transactions, retries, date semantics, external calls, permissions,
  and state transitions remain. Runtime rollback/isolation is not inferred
  from offline SQL or mocked service tests. Git metadata remains read-only.

Open questions: none within this bounded snapshot stage.

## User Stories

### P1: Issue and account for counter passes in their quoted currency

Acceptance Criteria:

1. WHEN a paid standalone key is issued from a USD config on a VN root or branch THEN the saved key SHALL contain its unchanged issuePrice and USD issueCurrencyCode. Session PURCHASE SHALL receive the same amount/currency through the explicit overload; batch issuance SHALL preserve count and use the same selected configuration. Lowercase usd/idr SHALL normalize to USD/IDR under Turkish locale.
2. IF a paid issue configuration has NULL, blank, or malformed currency THEN issuance SHALL fail with STANDALONE_CURRENCY_REQUIRED before key, purchase-lot, or revenue persistence. Zero-price issuance SHALL preserve existing zero amounts and allow NULL currency. Existing eligibility and bundled issuance SHALL remain covered by unchanged regression tests.
3. WHEN standalone revenue is recorded THEN currencyCode SHALL copy the key snapshot, while gross, commission, root/branch scope, custody, nonpositive guard, and idempotency stay unchanged. Legacy keys without a snapshot SHALL record NULL rather than country currency.
4. WHEN fee accrual uses a counter key with an issuePrice snapshot THEN it SHALL retain issueCurrencyCode and unchanged base/fee. Changing current config or country SHALL not relabel it. Missing price or currency evidence SHALL remain unknown and the existing royalty guard SHALL reject monetary totals. Bundled and guest-order key exclusions SHALL remain unchanged.
5. WHEN V105 expands an existing database THEN all old keys SHALL retain their old values and NULL currency. The database SHALL accept new NULL/uppercase three-letter codes, reject invalid codes and all changes to an existing code including NULL transitions, and allow unrelated key updates. Old-style INSERT without the new column SHALL remain valid.
6. The verification SHALL compile all main/test Java, run the affected and financial/royalty regressions, execute V105 against PostgreSQL offline with preservation/constraint assertions, and attempt Spring integration. Any context failure SHALL receive no runtime acceptance credit.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| PASSCURRENCY-01 | New writer and monetary readers, AC1–4 | Verify | Verified offline; Spring runtime pending |
| PASSCURRENCY-02 | Schema preservation and verification, AC5–6 | Verify | Verified offline; Spring runtime pending |

## Execution Plan

1. Add V105 and issueCurrencyCode to MoovPassKey. Capture config currency on
   issuance and pass explicit amount/currency to SessionLedgerService. Use the
   snapshot in standalone revenue and PlatformFeeCalculator. Add focused unit,
   SQL, and Spring tests. Gate: full Java compile, affected/broad JUnit, actual
   migration SQL preservation/constraints, and attempted integration.
   Commit intent: fix(moovpass): snapshot standalone issue currency.
2. Run independent spec/assertion verification and isolated fault injection;
   update CURRENCY_C11.md, BUSINESS_AUDIT_2026-10-19.md, and validation.md.
   No commit while metadata is read-only. No push, deployment, or real DB action.

Files: V105, MoovPassKey, MoovPassKeyServiceImpl, RevenueLedgerServiceImpl,
PlatformFeeCalculator, new focused tests/SQL fixtures, and the docs/spec above.

## Success Criteria

A new USD counter sale carries USD from its selected price to key, lot, revenue,
and royalty. Unknown legacy sources remain unknown. Existing money and key
operations remain unchanged and schema compatibility is proved offline.

## Verification outcome, 2026-10-24

Implementation and bounded offline verification are complete. All main/test
Java compiles; 416 tests across 41 classes pass, including the 17 new standalone
currency cases. The actual V105 migration and preservation/constraint fixture
pass on PostgreSQL 16.15 in single-user mode. Five isolated Java mutations and
one SQL mutation are detected without modifying repository source.

The continuation agent performed this review and fault injection; no separate
independent verifier ran for this slice. The planned independent review remains
pending. Two Spring integration cases fail context initialization because the
sandbox denies sockets. Neither case reaches assertions. Runtime acceptance,
commit, and deployment remain pending. See [validation.md](validation.md).
