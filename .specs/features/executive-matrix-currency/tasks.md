# Executive matrix revenue currency tasks

## Test Coverage Matrix

| Layer | Criteria | Proof |
| --- | --- | --- |
| Revenue provider/service | AC1–7 | ExecutiveMatrixCurrencyTest; existing executive tests |
| SQL | AC3 | matrix-currency fixtures against actual repository annotations |
| HTTP | AC5 | Standalone MockMvc over actual controller/service/advice; Spring integration attempted |
| Runtime | AC8 | Full Java compile, focused/broad units, PostgreSQL offline, attempted Spring integration |

## Gate Check Commands

Use cached javac/JUnit under `/tmp/moovpark-matrix-currency-check` when the Gradle
wrapper cannot write its lock. `setup.py` compiles all Java; `run.py` invokes
named JUnit tests; `sql.py` runs actual annotations on PostgreSQL single-user.
The focused gate includes ExecutiveMatrixCurrencyTest, RevenueMetricProviderTest,
ExecutiveDashboardServiceImplTest, and ExecutiveRevenueCurrencyTest. The broader
gate adds the existing financial/executive classes. Attempt
ExecutiveMatrixCurrencyIT with the existing executive integration regressions.
Context-startup failures receive no runtime acceptance credit.

## Execution Plan

T1 followed by T2. Local commits are unavailable because git metadata is read-only.

## Task Breakdown

### T1: Guard matrix revenue and propagate the business error

Depends on: none
Where: RevenueMetricProvider, ExecutiveDashboardServiceImpl, new focused tests/SQL fixtures.
Tests: AC1–8, ExecutiveMatrixCurrencyTest, ExecutiveMatrixCurrencyIT, matrix SQL fixture, existing executive regressions.
Gate: All Java compiles; focused/broad JUnit and actual-query SQL pass; integration attempted and limitations recorded.
Status: Complete for offline gate; runtime acceptance pending. No commit (read-only git metadata).

### T2: Independently verify the guard and record audit progress

Depends on: T1
Where: validation.md, CURRENCY_C11.md, BUSINESS_AUDIT_2026-10-19.md.
Tests: Independent mapping of all eight criteria; isolated behavior mutations; same proofs rerun.
Gate: Independent offline PASS with exact assertions; runtime limits explicit; diff whitespace clean.
Status: Complete for offline gate. Independent PASS, 8/8 criteria, 295 tests/28 classes, 6/6 isolated faults detected. Spring runtime acceptance pending; no commit (read-only git metadata).

## Author test adequacy

All unit paths below use
`src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveMatrixCurrencyTest.java`.

| Criterion | Located assertion | Outcome / level |
| --- | --- | --- |
| AC1 | Unit:75–77, `value()).isEqualByComparingTo("60")`, previous `40`, delta `50d`; :86–88 retains `-20`, `100`, `-120d`. | Signed current/previous values preserved. |
| AC2 | Unit:97–98, :106–107 invokes helper :217–218, `isInstanceOfSatisfying(BusinessException.class, ...getErrorCode()).isEqualTo(ERROR)`, and `never()).aggregateGrossByBranch(...)`. | Mixed, NULL, singleton mismatch reject before money reads. |
| AC3 | Unit:78, `currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to())`; `src/test/resources/revenue/matrix-currency-assert.sql:2` requires selected VND count 3, with subsequent assertions for previous NULL, net-zero history, root-own, empty scope, gap and amounts. | Correct service arguments plus actual-query PostgreSQL semantics. |
| AC4 | Unit:112–118, `isEmpty()`, currency `VND`, id `2`, name `Alpha`, `doesNotContainKey(REVENUE)`. | Missing data stays missing. |
| AC5 | Unit:124–134 checks all four consumers through real Java futures; :178 uses `status().isBadRequest()` and exact `errorCode`. | Standalone HTTP/advice executes; Spring security/async proxy remains pending. |
| AC6 | Unit:168, `isInstanceOf(CompletionException.class).hasCause(failure)`. | Non-business worker failure preserved. |
| AC7 | Unit:196–199, `readOnly()).isTrue()`, propagation `REQUIRES_NEW`, isolation `REPEATABLE_READ`. Existing executive/provider/export/trend cases pass. | Declaration verified; real transaction isolation pending. |
| AC8 | `/tmp/moovpark-matrix-currency-check/final-compile.log`, `focused.log`, `final-units.log`, `sql.log`, `integration.log`, `gradle.log`. | Compile, 52 focused and 285 broader units, SQL pass. Fourteen integration cases fail context startup, zero assertions. |

Reverse necessity mapping:

| New unit methods / assertions | Criterion | Keep |
| --- | --- | --- |
| matchingEvidencePreservesSignedCurrentPreviousAndDelta (:75–79), matchingEvidencePreservesNegativeRevenue (:86–88) | AC1/3 | Yes |
| mixedEvidenceRejectsBeforeAggregate (:97–98), unknownOrMislabeledSingletonRejectsBeforeAggregate (:106–107) | AC2 | Yes |
| emptyEvidenceKeepsNamedMissingCellsAndConfiguredCurrency (:112–118) | AC4 | Yes |
| asyncCurrencyFailureReachesEveryConsumerWithoutRendering (:124–134), httpAdviceReturnsExactCurrencyErrorAfterAsyncFailure (:178) | AC5 | Yes |
| matchingEvidenceKeepsMatrixOverviewAndXlsxValues (:142–159), httpMatrixRetainsKnownCurrencyAndAmounts (:188–190) | AC1/5/7 | Yes |
| unrelatedWorkerFailureKeepsCompletionExceptionAndCause (:168) | AC6 | Yes |
| providerDeclaresIndependentReadOnlyRepeatableRead (:196–199) | AC7 | Yes |
| Four new ExecutiveMatrixCurrencyIT methods | AC1/2/3/5/8, framework boundary | Yes, runtime pending |

Adequacy: all criteria have bounded proof; HTTP standalone results do not claim
Spring context, async proxy, security, JPA, or isolation acceptance. No existing
assertion was weakened, no tests were removed or skipped, and no unrelated code
was changed. Guidelines: project AGENTS.md and coding-guidelines/SKILL.md.
