# Validation: revenue currency guard, PASS for offline qualification

**Date:** 2026-10-23

**Spec:** `.specs/features/revenue-currency-guard/spec.md`

**Verifier:** fresh independent sub-agent; author and verifier are different agents.

**Scope:** the bounded reader changes in the dirty working tree based on
`1b901ea105e9b1c8e7138c84729cd892c8f10452`.

The offline evidence satisfies all five acceptance criteria within the spec's
stated runtime limitation. The independent financial unit gate passed 390/390
tests. The actual-query PostgreSQL fixture passed. All 12 isolated financial
mutants were killed. No implementation or coverage gap remains in this slice.

This verdict does not establish production readiness. The integration attempt
discovered 49 tests and failed all 49 during application-context initialization,
before assertions, because socket creation returned `Operation not permitted`.
HTTP wiring, Hibernate query execution, date parameter binding, transaction
propagation, and concurrent snapshot behavior remain unproven at runtime.

## Scope and completion

The spec uses three execution deliverables and explicitly omits a separate
`tasks.md`. Its execution plan supplies the gate obligations.

| Deliverable | Status | Evidence |
| --- | --- | --- |
| Scoped grouping, guard, label, unit and SQL regression cases | Complete for offline qualification | Exact assertions and actual-query SQL results below |
| Checked dashboard currency and HTTP integration cases | Code and cases complete; runtime blocked | Three dashboard units pass; six new integration methods compile, but cannot reach assertions |
| Compile, financial regressions, SQL checks, integration attempt, independent validation | Complete for offline qualification | Main/test compilation exit 0; 390 units pass; SQL passes; 49 runtime tests blocked; 12 mutants killed |

The reviewed production surface is limited to the two new repository grouping
queries, `RevenueLedgerServiceImpl.getSummaryForPartner`, and the currency
forwarded by `StatisticsServiceImpl.getCenterDashboard`. Existing writer changes,
V104, executive metrics, settlement, and the broader dirty tree are outside this
verification. V104 remains a prerequisite for this binary.

## Spec-anchored acceptance evidence

All citations below are relative to the backend repository root. These are exact
test assertions, not call-count substitutes for financial payload checks.

| AC | Spec-defined outcome | Assertion evidence | Assessment |
| --- | --- | --- | --- |
| AC1: one known currency for root and branch | VN partner, USD receipt 100 and reversal -40 produce USD gross 60 and net 12; existing payload arithmetic remains | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencySummaryTest.java:63`: `assertThat(result.currencyCode()).isEqualTo("USD")`; lines 64–65 assert gross `60` and net `12`. The method at line 38 runs for both branch values. Line 68 uses `containsExactly` for signed source breakdown records; line 71 uses `containsExactly` for both signed daily points. Lines 74–76 assert zero fee and net-after-fee `60`; lines 77–83 assert custody branch ID/name, collected `100`, held-by-branch `20`, held-by-root `70`, and unknown `10`. Line 86 asserts the exact root partner breakdown. Lines 105–107 assert fee rate `0.05`, fee `3`, and net-after-fee `57` for a COMPLEX. | PASS offline |
| AC2: reject multiple or any NULL currency before monetary queries | `BusinessException`, exact `REVENUE_CURRENCY_REVIEW_REQUIRED`, HTTP advice status 400; zero-net and zero rows remain evidence | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencySummaryTest.java:138`: `assertThatThrownBy(...).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo("REVENUE_CURRENCY_REVIEW_REQUIRED")`; line 142: `verifyNoMoreInteractions(ledger)` after the scoped grouping verification. Methods at lines 120, 126, and 132 test mixed, NULL-only, and known-plus-NULL for both scopes. Lines 148–149 assert status `400` and the exact advice error property. `src/test/resources/revenue/currency-summary-assert.sql:12` requires net-zero mixed history to retain USD count 2 and VND count 1. | PASS offline service, advice, and SQL; HTTP execution blocked |
| AC3: scope, inclusive dates, all rows including NULL and reversals | Root uses complex ID, branch uses zone ID; no other tenant, branch, or date leaks; each row counts | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencySummaryTest.java:140` and line 141 verify grouping with partner ID `2`, `start`, and `end`; lines 27–28 define `from.atStartOfDay()` and `to.atTime(LocalTime.MAX)`. Lines 88–89 forbid the other grouping method. `src/test/resources/revenue/currency-summary-assert.sql:2` requires exactly three root groups: USD count 2, VND count 1, NULL count 1. Line 8 requires exactly one branch group, USD count 2. Line 17 requires an empty unrelated scope. Fixture lines 6–12 include both exact inclusive bounds, a negative reversal, zero rows, NULL, outside dates, and another tenant. | PASS offline actual-query SQL and service parameter selection |
| AC4: empty summary and dashboard behavior | Empty currency is NULL and totals zero; dashboard forwards USD/60; review error propagates; empty dashboard may show country default | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencySummaryTest.java:114`: `assertThat(result.currencyCode()).isNull()`; lines 115–116 assert both totals zero for root and branch. `src/test/java/com/moovpark/moovparkbackend/services/impl/StatisticsRevenueCurrencyTest.java:42` asserts dashboard currency `USD`; line 43 asserts total `60`. Lines 50–51 assert propagated `BusinessException` and exact code. Lines 60–61 assert empty dashboard `VND` and zero revenue. | PASS offline |
| AC5: independent snapshot declaration and preservation | Read-only, REQUIRES_NEW, REPEATABLE_READ; runtime behavior explicitly unproven; no new schema/data/route/permission change | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencySummaryTest.java:155`: `assertThat(contract.readOnly()).isTrue()`; line 156: propagation equals `Propagation.REQUIRES_NEW`; line 157: isolation equals `Isolation.REPEATABLE_READ`. Production annotation is at `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:640`. The bounded diff adds no DDL, data update, route, or authorization rule. | PASS configuration and bounded preservation review; runtime unproven as specified |

**Spec precision:** five criteria have defined outcomes; no precision gap.

The known-currency integration assertion is at
`src/test/java/com/moovpark/moovparkbackend/security/RevenueCurrencySummaryIT.java:40`:
HTTP 200, `$.currencyCode == USD`, and `$.grossTotal == 60`. Unknown-zero and
net-zero mixed cases assert HTTP 400 and the exact error code at lines 46–47 and
53–54. These compiled assertions are pending execution, not passing evidence.

The existing exception advice creates `HttpStatus.BAD_REQUEST` at
`src/main/java/com/moovpark/moovparkbackend/exceptions/GlobalExceptionHandler.java:117`
and copies the exact error code at line 124. The existing controller forwards
the authenticated partner's request to the guarded reader at
`src/main/java/com/moovpark/moovparkbackend/controllers/PartnerRevenueController.java:63`.
Neither file changed for this reader slice.

## Reverse test mapping

Every new test maps to a criterion. Parameterized service methods run twice.

| Test method | AC | Execution evidence |
| --- | --- | --- |
| `RevenueCurrencySummaryTest.oneKnownCurrencyLabelsSignedTotalsDespiteDifferentCountry` | AC1, AC3 | 2 passing unit cases |
| `RevenueCurrencySummaryTest.complexPlatformFeeKeepsItsExistingRateAndArithmetic` | AC1 | 1 passing unit case |
| `RevenueCurrencySummaryTest.emptyPeriodHasNoInventedCurrency` | AC4 | 2 passing unit cases |
| `RevenueCurrencySummaryTest.mixedPeriodCannotReachMonetaryQueries` | AC2, AC3 | 2 passing unit cases |
| `RevenueCurrencySummaryTest.unknownCurrencyCannotReachMonetaryQueries` | AC2, AC3 | 2 passing unit cases |
| `RevenueCurrencySummaryTest.knownAndUnknownRowsCannotBeRelabelledAsKnown` | AC2, AC3 | 2 passing unit cases |
| `RevenueCurrencySummaryTest.reviewErrorRetainsHttp400AndExactCode` | AC2 | 1 passing unit case |
| `RevenueCurrencySummaryTest.summaryDeclaresAnIndependentReadOnlyRepeatableSnapshot` | AC5 | 1 passing unit case |
| `StatisticsRevenueCurrencyTest.dashboardUsesCheckedLedgerCurrency` | AC4 | 1 passing unit case |
| `StatisticsRevenueCurrencyTest.dashboardDoesNotFallBackWhenSummaryNeedsReview` | AC4 | 1 passing unit case |
| `StatisticsRevenueCurrencyTest.emptyDashboardRetainsConfiguredDisplayCurrency` | AC4 | 1 passing unit case |
| `RevenueCurrencySummaryIT.ownerSeesLedgerUsdEvenWhenCountryIsVn` | AC1, AC2 | Compiled; runtime blocked |
| `RevenueCurrencySummaryIT.zeroUnknownRowRequiresReview` | AC2 | Compiled; runtime blocked |
| `RevenueCurrencySummaryIT.netZeroMixedHistoryStillRequiresReview` | AC2 | Compiled; runtime blocked |
| `RevenueCurrencySummaryIT.branchDoesNotInheritAnotherBranchesCurrency` | AC2, AC3 | Compiled; runtime blocked |
| `RevenueCurrencySummaryIT.emptyPeriodStillReturnsZero` | AC4 | Compiled; runtime blocked |
| `RevenueCurrencySummaryIT.actualGroupingCountsNullAndKeepsBranchScope` | AC3 | Compiled; runtime blocked |
| SQL root, branch, cancelled, and empty assertions | AC2, AC3, AC4 | Passed independently on PostgreSQL |

## Gate results and integrity

The author ran `/tmp/moovpark-currency-summary/check-java.py`: all main and test
sources compiled with exit 0. The expanded summary test then compiled with exit
0, and the final bounded financial suite passed 390/390 with zero skips in
`/tmp/moovpark-currency-summary/unit-final.log`.

The verifier independently reran the same bounded class list using `AuditTests`
and the compiled runtime classpath. The command is reproduced by
`python3 /tmp/moovpark-currency-verifier/sensor.py`. The baseline exited 0:
390 discovered, 390 started, 390 successful, zero failed, zero skipped, and zero
aborted. Evidence: `/tmp/moovpark-currency-verifier/baseline-unit.log`.

The pre-reader financial baseline had 374 tests. This slice adds 16 unit cases,
giving 390. The affected reader tests are new; existing assertions were not
weakened or deleted. The broader historical dirty tree is not attributed to
this change.

The integration attempt in
`/tmp/moovpark-currency-summary/integration.log` discovered 49 tests, started 49,
skipped zero, succeeded zero, and failed 49. The root failure is
`java.net.SocketException: Operation not permitted` while initializing the test
database. Later failures reuse that failed application context. None reached a
business assertion. This runtime gate remains blocked and is not reported as
passing or silently skipped.

For independent SQL execution, the verifier initialized a fresh PostgreSQL
cluster at `/tmp/moovpark-currency-verifier/pgdata` and used single-user mode.
The harness extracts the actual `@Query` strings for `currencyGroupsComplex`
and `currencyGroupsZone`; it changes entity/property names to SQL identifiers,
translates `COUNT(r)` to `COUNT(*)`, and binds the fixture parameters. It does
not substitute hand-written grouping predicates. The fixture and assertions
remain unchanged. Baseline process exit was 0, SQL errors were zero, and the
success marker was present in
`/tmp/moovpark-currency-verifier/baseline-sql.log`.

This SQL proof covers logical filters, counts, and inclusive bounds at
PostgreSQL microsecond precision. The existing service continues using
`LocalTime.MAX`; JDBC conversion, database precision rounding, Hibernate
translation, and runtime binding remain unproven.

## Financial discrimination sensor

Depth: expanded manual financial sensor, 12 valid isolated mutations. Each Java
mutant compiled successfully into its own directory. The mutant directory came
first on the test classpath; shared compiled classes were never overwritten.
Every Java kill was an expected assertion failure in the mapped tests.

| Mutation | Production location | Injected fault | Observed result |
| --- | --- | --- | --- |
| J1 | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:667` | Change multiple-currency threshold from `> 1` to `> 2` | Killed: 4 mixed/known-plus-NULL assertions fail |
| J2 | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:667` | Disable the NULL-only currency rejection | Killed: 2 NULL-only assertions fail |
| J3 | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:671` | Label nonempty known-currency history `VND` | Killed: 3 assertions expect USD and observe VND |
| J4 | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:671` | Invent USD for empty history | Killed: 2 assertions expect NULL and observe USD |
| J5 | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:642` | Change REQUIRES_NEW to REQUIRED | Killed: exact propagation assertion fails |
| J6 | `src/main/java/com/moovpark/moovparkbackend/services/impl/StatisticsServiceImpl.java:692` | Force dashboard to use country currency | Killed: dashboard expects USD and observes VND |
| S1 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:19` | Use `COUNT(r.currencyCode)` in both new queries | Killed: root NULL row count assertion raises its expected exception |
| S2 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:21` | Remove complex scope predicate | Killed: root scope assertion raises its expected exception |
| S3 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:30` | Remove zone scope predicate | Killed: branch scope assertion raises its expected exception |
| S4 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:21` | Make lower date bound exclusive in both new queries | Killed: inclusive-date assertion raises its expected exception |
| S5 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:21` | Make upper date bound exclusive in both new queries | Killed: inclusive-date assertion raises its expected exception |
| S6 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:22` | Exclude zero and negative rows in both new queries | Killed: row-count/group assertion raises its expected exception |

PostgreSQL single-user mode can exit 0 after a SQL exception. SQL kills were
therefore determined from the expected assertion error text, not process exit
alone. No syntax, startup, or unrelated SQL error was counted as a kill.

Results and logs are in `/tmp/moovpark-currency-verifier/results.json` and the
corresponding `J*.log` and `S*.log` files. Result: **12 killed, zero survived**.

The verifier captured exact real-tree porcelain and SHA-256 hashes for every
file under `src/` before and after the sensor. Both matched. Scratch mutation
sources, class files, SQL, and database files remained under `/tmp`; no real
code or test changed. The only repository file written by the verifier is this
report, after the isolation comparison. Scratch artifacts remain for audit.

## Code quality and limits

| Check | Assessment |
| --- | --- |
| Minimum code and no speculative abstraction | Pass: two explicit query methods and one small guard |
| Surgical production scope | Pass: summary accounting construction remains unchanged; currency source and snapshot declaration change |
| Existing patterns | Pass: root/zone query split, BusinessException advice, and response records are reused |
| Payload and conjunction assertions | Pass: exact currency, signed amounts, breakdown, trend, custody, and fee payloads are asserted |
| Per-layer coverage | Service/advice and actual-query SQL pass; happy, empty, ambiguity, branch, and actual JPA integration cases exist but runtime is blocked |
| No unclaimed new tests | Pass: reverse mapping above covers every new method |
| No new schema, financial data, route, or authorization change | Pass for the bounded reader slice; no production database action occurred |
| Guidelines | Applied `coding-guidelines/SKILL.md` and `tlc-spec-driven/references/coding-principles.md`; no CONTRIBUTING.md found |

Interactive UAT does not apply to this backend-only slice. No financial
conversion, multi-currency grouped response, historical reconciliation, or
cash-movement accounting is claimed. No commit or deployment occurred.

## Traceability and next proof

| Requirement | Assessment |
| --- | --- |
| REVCURRENCY-01 | Verified for offline qualification, AC1–4; HTTP runtime remains pending |
| REVCURRENCY-02 | Verified declaration and bounded preservation, AC5; runtime snapshot behavior remains pending |

No fix task or lesson is required by the final clean offline verification.
Run the integration suite in a socket-capable environment before claiming
runtime or production readiness. That run must exercise the existing finance
authorization checks, HTTP error serialization, actual Hibernate grouping,
date binding, and independent repeatable-read transaction behavior.
