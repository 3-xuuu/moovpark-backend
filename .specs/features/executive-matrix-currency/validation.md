# Executive matrix revenue currency validation

## Validation: PASS for offline acceptance

- Date: 2026-10-23.
- Verifier: independent sub-agent; author and verifier are different agents.
- Spec: `.specs/features/executive-matrix-currency/spec.md`, all eight criteria.
- Reviewed surface: working changes based on `28a533443d12554c9b15d376fd6988ccec287a89`.
  This slice adds the provider currency guard/transaction and async business-error
  propagation. The earlier trend/query changes coexist and are regression-tested.
- Runtime Spring security, Hibernate binding, `@Async` proxy execution, and
  transaction isolation remain unproven. The spec requires the attempted runtime
  gate and explicitly retains this limitation; this verdict covers offline proof.

## Task completion and measured gates

T1 has passing offline proof. T2's independent review is complete; the orchestrator
records audit progress and task/spec status. No commit, deployment, or production
database action occurred. Git metadata is read-only.

| Gate | Independently observed result |
| --- | --- |
| All main/test Java | Author `setup.py` exits 0 for both source sets; full compilation logs inspected. Existing deprecation/removal warnings remain. This compilation was not independently repeated. |
| Focused JUnit | `JAVA_TOOL_OPTIONS=-Djava.awt.headless=true python3 /tmp/moovpark-matrix-currency-check/verify-run.py` with matrix/provider/service/trend classes: 52 passed, 0 failed/skipped. Named test identifiers confirm all 19 new cases ran. |
| Broad financial/executive JUnit | Same launcher, 25 classes: 285 passed, 0 failed/skipped. |
| Other matrix providers | EnrollmentMetricProviderTest, ReceivableMetricProviderTest, StaffCostRatioMetricProviderTest: 10 passed, 0 failed/skipped. These three classes are disjoint from the broad gate: **295 unique tests across 28 classes**. |
| Actual-query SQL | `python3 /tmp/moovpark-matrix-currency-check/sql.py`: PostgreSQL 16.15 single-user reports `Matrix currency fixture passed`, no SQL errors. Both evidence and aggregate are extracted from actual repository annotations. |
| Isolated sensor | Six valid mutations compile and fail their focused proofs; all six detected. Source/resource SHA manifests and whole-tree porcelain match before/after. |
| Spring integration attempt | 14 discovered, 14 context initialization failures, no integration assertion executed. Root cause: `java.net.SocketException: Operation not permitted` while creating embedded PostgreSQL sockets. Author runtime log independently inspected. |
| Gradle wrapper | Read-only `.zip.lck` below `/home/dat-tran/.gradle` blocks the wrapper. Cached javac/JUnit execution above is the measured fallback, not a passing Gradle run. |
| Whitespace | `git diff --check` exits 0. |

The previous 25-class gate had 266 cases. This slice adds 19 cases, producing 285;
the ten additional existing provider cases are reported separately to avoid
double counting. No existing test was removed, skipped, or weakened. The new unit
class has 11 methods: seven ordinary tests and parameterized sets of 2, 2, 4,
and 4 cases. Four Spring integration methods were added but remain unexecuted.

## Spec-anchored assertion mapping

Unit references identify
`src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveMatrixCurrencyTest.java`.
SQL references identify `src/test/resources/revenue/matrix-currency-assert.sql`.
Every unit assertion cited below executed successfully; runtime integration
citations describe pending intent only.

| AC | Spec-defined outcome | Located proof and assessment |
| --- | --- | --- |
| 1 | Configured VND retains current 60, previous 40, delta 50, names and scope; signed values survive. | `ExecutiveMatrixCurrencyTest.java:74` asserts `containsOnlyKeys(2)`; lines 75–77 assert `value=60`, `previousValue=40`, `deltaPercent=50d`. Lines 86–88 assert `-20`, `100`, `-120d`. Lines 142–153 assert VND, Alpha, and exact matrix/overview values. Lines 157–159 inspect actual XLSX currency/name/value. PASS. |
| 2 | Mixed, NULL, or mismatched singleton rejects with exact code before aggregate. | `ExecutiveMatrixCurrencyTest.java:97` and line 106 invoke the exact BusinessException helper at lines 217–218: `assertThat(error.getErrorCode()).isEqualTo(ERROR)`, where line 36 fixes `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED`. Lines 98 and 107 assert `never()).aggregateGrossByBranch(...)`. Both two-case parameter sets ran. PASS. |
| 3 | Evidence uses authorized root/branches and inclusive prevFrom-to interval, retaining zero/negative/previous/root-own/reversed history. | `ExecutiveMatrixCurrencyTest.java:78` verifies `currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to())`; line 79 verifies unchanged aggregate bounds. `matrix-currency-assert.sql:2` requires selected VND count 3; lines 6–14 retain previous NULL zero and reversed USD history; lines 16–26 cover root-own COALESCE, empty selection, and fractional gap. Fixture lines 7–8 sit exactly on lower/upper bounds; lines 17–19 provide excluded dates and another root. SQL line 29 asserts `branchid=2 AND curvalue=60 AND prevvalue=40`. PASS SQL semantics and service arguments; Hibernate binding pending. |
| 4 | Empty evidence/aggregate returns no revenue cells, retaining VND and named rows. | `ExecutiveMatrixCurrencyTest.java:112` asserts provider `isEmpty()`; lines 114–118 assert VND, branch 2, Alpha, and `doesNotContainKey(REVENUE)`. PASS. |
| 5 | Async currency failure reaches matrix/overview/XLSX/PDF as exact BusinessException; HTTP advice gives 400 and exact code; no partial render. | `ExecutiveMatrixCurrencyTest.java:126` applies the exact helper at lines 217–218 to all four consumers. Its worker uses a real CompletableFuture at line 61, so losing unwrap is observable. Lines 177–179 assert `status().isBadRequest()`, exact `$.errorCode`, and no PDF renderer interactions for all four routes. Standalone MockMvc exercises actual controller/service/advice, without security/transaction/async proxies. PASS at those levels; real Spring route execution pending. |
| 6 | Non-business worker failures retain CompletionException and original cause. | `ExecutiveMatrixCurrencyTest.java:167` asserts `isInstanceOf(CompletionException.class).hasCause(failure)` after a failed worker future. PASS. |
| 7 | Provider declares read-only independent REPEATABLE_READ; surrounding metrics, country guard, trend, and exports retain regressions. | `ExecutiveMatrixCurrencyTest.java:196`–199 assert annotation existence, `readOnly=true`, `REQUIRES_NEW`, `REPEATABLE_READ`. Existing `ExecutiveDashboardServiceImplTest.java:179`–183 still rejects mixed branch countries, lines 199–200 retain missing-country inheritance, and lines 215–216 retain known SGD. All 19 ExecutiveRevenueCurrencyTest cases pass. Other-provider assertions include `ReceivableMetricProviderTest.java:49`–51 (2500000 with NULL previous/delta), `EnrollmentMetricProviderTest.java:71`–72 (7 and 2), `StaffCostRatioMetricProviderTest.java:31`–32 (25, 20, 25%). Export regressions at `ExecutiveDashboardExportServiceTest.java:38`–40 and line 49 pass. PASS declarations/preservation; actual isolation pending. |
| 8 | Compile, affected units, actual-query SQL, and integration attempt; blocked runtime acceptance stays pending. | Compilation logs record main/test exits 0. Independent unit gates above pass 295 unique cases. SQL fixture passes. `integration.log` records 14 context failures before assertions; no runtime credit is assigned. PASS for the explicitly bounded verification contract. |

All eight criteria have located evidence. No spec-precision gap or uncovered
offline outcome was found. The response intentionally retains configured matrix
currency; known USD under configured VND is rejected rather than relabeling
receivable/payroll values without evidence.

## Reverse test necessity

| New unit method | Requirement |
| --- | --- |
| matchingEvidencePreservesSignedCurrentPreviousAndDelta | AC1/3, exact current/previous/delta and query arguments. |
| matchingEvidencePreservesNegativeRevenue | AC1, signed revenue preservation. |
| mixedEvidenceRejectsBeforeAggregate (2 cases) | AC2, mixed known and known/NULL evidence. |
| unknownOrMislabeledSingletonRejectsBeforeAggregate (2 cases) | AC2, sole NULL and known currency differing from configured unit. |
| emptyEvidenceKeepsNamedMissingCellsAndConfiguredCurrency | AC4, missing-data semantics and stable label/name. |
| asyncCurrencyFailureReachesEveryConsumerWithoutRendering (4 cases) | AC5, all four consumers observe domain error. |
| matchingEvidenceKeepsMatrixOverviewAndXlsxValues | AC1/7, response/export payload preservation. |
| unrelatedWorkerFailureKeepsCompletionExceptionAndCause | AC6, unrelated failures retain previous semantics. |
| httpAdviceReturnsExactCurrencyErrorAfterAsyncFailure (4 cases) | AC5, controller/advice boundary and exact 400/code. |
| httpMatrixRetainsKnownCurrencyAndAmounts | AC1/5, boundary success payload. |
| providerDeclaresIndependentReadOnlyRepeatableRead | AC7, exact transaction configuration. |

The four methods in `ExecutiveMatrixCurrencyIT.java` map to AC1/7/8 at line 37,
AC2/3/5/8 at line 49, AC2/8 at line 60, and AC3/8 at line 68. Their intended
assertions cover the real security/async/JPA path and therefore do not duplicate
the executed boundary proof's runtime claim. They receive no execution credit.
Every SQL assertion maps to AC3. No speculative test outside this slice was added.

## Discrimination sensor

Expanded financial-path sensor: six valid scratch mutations, six killed, zero
survivors. Javac compiled each copied source and the resulting class shadowed only
that source on the scratch classpath. Real source/tests were never modified.

| Fault | Production location | Focused proof and result |
| --- | --- | --- |
| Accept singleton NULL | `RevenueMetricProvider.java:44`, replace NULL alternative with non-NULL conjunction. | `unknownOrMislabeledSingletonRejectsBeforeAggregate` rejects the mutation. |
| Accept two currency groups | `RevenueMetricProvider.java:43`, change `> 1` to `> 2`. | `mixedEvidenceRejectsBeforeAggregate` fails both expected rejection cases. |
| Accept differently labeled singleton | `RevenueMetricProvider.java:44`, remove mismatch condition. | USD singleton rejection assertion fails. |
| Ignore previous-period evidence | `RevenueMetricProvider.java:42`, use `scope.from()` instead of `scope.prevFrom()`. | `matchingEvidencePreservesSignedCurrentPreviousAndDelta` fails line 78 with actual Sep 1 versus required Aug 2 argument. |
| Lose domain-error unwrap | `ExecutiveDashboardServiceImpl.java:114`, remove BusinessException rethrow. | `asyncCurrencyFailureReachesEveryConsumerWithoutRendering` now sees CompletionException and fails. |
| Weaken isolation declaration | `RevenueMetricProvider.java:39`, replace REPEATABLE_READ with READ_COMMITTED. | `providerDeclaresIndependentReadOnlyRepeatableRead` fails exact annotation assertion. |

Initial sensor classification did not recognize Mockito's `Argument(s) are
different!` wording for the previous-period mutation. Full output shows the
intended assertion failure, not an environment/compilation failure. Corrected
assessment records this explicitly. No actual mutant survived.

Before/after SHA256 manifests cover every file below `src/main` and `src/test`;
whole-tree `git status --porcelain=v1` also matches exactly. Scratch source/classes
were deleted. No stash, source edit, or commit occurred during verification.

## Code quality and remaining limits

- Production changes are limited to provider validation/transaction declaration
  and unwrapping existing domain errors after future completion. No new state,
  abstraction, SQL query, writer, migration, or country/source rule was added.
- Existing non-business async failures keep their wrapper and cause. Valid money
  still uses the original signed aggregate and metric calculations.
- Guidelines followed: project AGENTS.md, coding-guidelines, surgical-patch, and
  tlc-spec-driven coding principles. Existing comments/tests were preserved.
- Standalone MockMvc proves request mapping, serialization, and advice in its
  assembly. It does not prove Spring Security, actual `@Async` proxies, Hibernate
  query binding, cache behavior, or isolation. The four new Spring methods plus
  ten existing executive methods must run in a socket-capable environment.
- Other matrix monetary metrics, royalty, grouped currency responses, FX,
  historical reconciliation, and frontend work remain outside this guard.

Local evidence directory: `/tmp/moovpark-matrix-currency-check`.
`verifier-focused.log`, `verifier-units.log`, `verifier-other-providers.log`,
`verifier-sql.log`, `verifier-sensor/assessment.json`, and the manifest files
contain independent execution evidence. `final-compile.log`, `integration.log`,
and `gradle.log` contain the inspected author gates. Temporary logs are local
evidence, not portable repository artifacts.

No fix tasks or lessons were recorded because the independent review found no
uncovered offline criterion, surviving fault, or source/test defect.
