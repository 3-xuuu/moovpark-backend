# Executive revenue currency guard

Sources: `.specs/features/executive-revenue-currency/spec.md` (all six acceptance criteria).

## Out of scope

Matrix, overview, exports, payroll ratios, royalty, FX, historical reconciliation,
schema changes, and frontend changes remain separate C11/C12 work.

## Landing

Reuse the existing selected-branch authorization, signed revenue query, response,
and C11 single-currency guard pattern. No irreversible data or contract migration.
The existing HTTP 400 business-error envelope carries
`EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED`.

## Checks

One slice: repository query, trend reader, focused unit/SQL/HTTP regressions.

- **C1 (AC1):** VN root with USD evidence returns USD and signed monthly 60,
  preserving names/order/empty series. Proof:
  `ExecutiveRevenueCurrencyTest.usdEvidenceLabelsSignedMonthlyRevenueAndPreservesSeriesPayload`.
- **C2 (AC2):** Mixed or NULL evidence rejects before aggregation; advice uses
  HTTP 400 and the exact code. Proof: `ExecutiveRevenueCurrencyTest` methods
  `mixedKnownOrNullEvidenceStopsBeforeRevenueAggregate`,
  `nullOnlyEvidenceCannotBeTreatedAsEmpty`,
  `currencyReviewRetainsExactHttpStatusAndCode`; SQL fixture retains zero and
  fully reversed history. HTTP proof: `ExecutiveRevenueCurrencyIT`.
- **C3 (AC3):** Root, selected branches, root-own sales, and inclusive date bounds
  match the aggregate. Proof: `executive-currency-assert.sql` against extracted
  repository queries, plus unit scope/authorization methods and
  `ExecutiveRevenueCurrencyIT.actualQueryKeepsSelectedScopeAndInclusiveBounds`.
- **C4 (AC4):** Empty evidence returns NULL currency and named empty series.
  Proof: `ExecutiveRevenueCurrencyTest.emptyLedgerKeepsNamedEmptySeriesAndNoCurrency`.
- **C5 (AC5):** Other metrics retain values 4.5, 3, and 25%, configured VND,
  and existing buckets; unsupported/forbidden requests fail before revenue reads.
  Proof: corresponding `ExecutiveRevenueCurrencyTest` methods for satisfaction,
  enrollment, payroll ratio, unsupported metric, and forbidden branch.
- **C6 (AC6):** Reader declares read-only REQUIRES_NEW/REPEATABLE_READ.
  Proof: `ExecutiveRevenueCurrencyTest.trendDeclaresIndependentReadOnlyRepeatableReadSnapshot`.
  Compile all main/test Java; run affected tests and attempt Spring integration.
  Runtime HTTP/JPA/isolation stay unverified when context startup is blocked.

## Swept

- Validation/failure modes: C2/C5; existing metric and branch checks retained.
- Authorization: C3/C5; existing route roles and operational branches retained.
- Concurrency: C6; declaration proof only until Spring runtime can execute.
- Idempotency/retry, lifecycle, state transitions: read-only, no new writes.
- External failures: database exceptions retain existing handling.
- Observability: existing business-error response; no new logging contract.

## Handoff

One slice, approximately 10k tokens of relevant source; build stays in this agent.
A fresh verifier checks the final diff and reruns proofs. Existing unfinished
query/spec/test are continued in place; no push, deployment, or production writes.
