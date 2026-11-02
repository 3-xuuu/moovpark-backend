# Executive financial currency validation

## Validation: PASS — bounded offline verification

**Date:** 2026-10-24  
**Verifier:** fresh independent verifier; implementation author and verifier differ.  
**Spec:** `.specs/features/executive-financial-currency/spec.md`  
**Diff surface:** four existing Java files and four new test/fixture files named in T1, compared with `/tmp/moovpark-executive-financial-currency-check/baseline-status.txt`, `baseline.patch`, and `baseline-hashes.json`. The surrounding dirty tree predates this slice. No commit range is available because Git metadata is read-only.

This verdict accepts provider behavior, standalone HTTP behavior, actual repository SQL, compilation, and the specified integration attempt. It does **not** certify a running Spring application, transactional interception, real authorization/filter wiring, Hibernate projection binding, or a shared snapshot across asynchronous workers. Three Spring integration cases failed during context startup with `java.net.SocketException: Operation not permitted`; none earns runtime acceptance credit.

## Task completion

| Task | Verification status | Notes |
| --- | --- | --- |
| T1 | Offline acceptance satisfied | Guard outcomes, exact errors, SQL semantics and integration attempt measured. |
| T2 | Independent verification complete | Report and discrimination sensor complete. Audit document updates and final feature bookkeeping remain orchestrator-owned. |

## Spec-anchored acceptance criteria

Paths in this table are relative to the backend root. `ExecutiveFinancialCurrencyTest.java` is under `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/`; SQL assertions are under `src/test/resources/revenue/`.

| AC | Spec-defined outcome | Assertion evidence | Result |
| --- | --- | --- | --- |
| 1 | Compatible debt preserves snapshot; previous/delta NULL; missing remains missing; existing zero remains zero | `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:46`: `cell.value().isEqualByComparingTo("2500000")`; line 47: previous/delta `isNull()`; lines 74/78: `isEmpty()` and `value().isZero()`; `src/test/resources/revenue/financial-currency-assert.sql:13`: branch 2 current=150, previous=100; line 17: paid-only branch 5 current=0. | PASS |
| 2 | NULL/blank/different/multiple debt currencies fail before aggregation with exact debt code | `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:58`: `error(..., DEBT_ERROR)` for NULL, empty, space and USD parameters; line 59: aggregate `never()`; lines 68–69 mixed VND+NULL/USD rejection before aggregate; line 183: `getErrorCode().isEqualTo(code)`, debt constant at line 31. | PASS |
| 3 | Exact selected branches; DUE only; due date strictly before end, including stock before start and zero/negative amounts; excluded states/dates do not contribute | `src/test/resources/revenue/financial-currency-assert.sql:3`: one VND group with count=2; lines 7–8: NULL count=1 and USD count=2; line 11: empty branch evidence absent; line 13: exact stock values 150/100. Fixture includes earlier January stock, boundary September 30, future/NULL dates, sibling branch, paid/draft/cancelled rows, zero/negative and cancelling amounts. Actual annotation SQL executed; six SQL sensor cases strengthen this evidence. | PASS |
| 4 | Current 250/1000=25%, prior 100/500=20%, relative delta=25%; nonpositive revenue and missing preserve behavior | `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:96`: value=25; lines 97–98: previous=20 and delta=25d; line 79: empty ratio remains empty. `src/test/java/com/moovpark/moovparkbackend/services/executive/metrics/StaffCostRatioMetricProviderTest.java:35`: zero revenue has no key; line 36: negative revenue has no key; lines 40–41: nonpositive prior revenue preserves value 25 with NULL previous/delta. | PASS |
| 5 | Either source rejects NULL/blank/multiple/different currencies before both aggregates, including previous/zero/negative evidence | `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:114`: exact COST_ERROR for each source and NULL/empty/space/USD; lines 116–117: both aggregates `never()`; lines 128/130–131: mixed evidence exact rejection and both aggregates `never()`; line 183 checks exact code. `src/test/resources/revenue/financial-currency-assert.sql:25`: payroll NULL count=1; line 26: USD count=2; fixture puts NULL zero in previous period and USD negative/positive cancelling current amounts. | PASS |
| 6 | Payroll selected branches, LOCKED/APPROVED/PAID and inclusive previous-start/current-end; provider transaction declarations exact | `src/test/resources/revenue/financial-currency-assert.sql:21`: one VND group count=3; lines 25–26: unknown and cancelling rows counted; line 29: empty scope absent; line 31: current=250, previous=100. Fixture includes exact outer boundaries, draft, outside dates and sibling item. `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:100`: exact payroll evidence scope/range; lines 138–140 assert both providers readOnly=true, REQUIRES_NEW, REPEATABLE_READ. | PASS for SQL/declarations; runtime interception unproven |
| 7 | Both asynchronous currency errors reach matrix, overview, XLSX, PDF as HTTP 400 with exact codes before file rendering; regressions preserved | `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveFinancialCurrencyTest.java:144`: all four route parameters; line 146: both providers; lines 159–160 execute real `CompletableFuture.supplyAsync`; lines 170–171 assert 400 and exact debt/cost code; line 172: PDF renderer has no interactions. Real controller, service, exports and advice participate; persistence and runner are mocked. Existing `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveMatrixCurrencyTest.java:178` preserves revenue HTTP 400/exact code; lines 167–169 preserve unrelated CompletionException/cause; lines 188–190 preserve HTTP 200 VND/60/40; `src/test/java/com/moovpark/moovparkbackend/services/executive/ExecutiveDashboardExportServiceTest.java:40` asserts XLSX value 125000000; line 49 checks PDF renderer output. Existing scope assertions: `src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveDashboardServiceImplTest.java:139` own branch=101, line 284 forbidden branch rejection. | PASS offline; Spring/security runtime unproven |
| 8 | Full Java compile, focused/broad regressions, actual PostgreSQL annotation SQL, attempted integration, fresh verifier; no startup acceptance credit | Gate records below. Executable integration intent: `src/test/java/com/moovpark/moovparkbackend/security/ExecutiveFinancialCurrencyIT.java:25` HTTP 400 debt; lines 34–37 HTTP 200/VND/snapshot 100/NULL previous; lines 49–50 HTTP 400 exact staff code. All three stop before assertions because embedded PostgreSQL cannot open socket. | PASS for prescribed verification/attempt only |

**Spec precision:** no ambiguous outcome prevented bounded verification. Nonpositive/missing semantics explicitly preserve existing behavior; exact legacy assertions supply the expected states. No runtime assertion is represented as passed.

## Gate results

Harness root: `/tmp/moovpark-executive-financial-currency-check/`. Commands use cached jars and a JUnit Platform launcher; this is not a successful Gradle execution.

| Gate | Command | Measured result |
| --- | --- | --- |
| All main/test Java | `python3 /tmp/moovpark-executive-financial-currency-check/setup.py` | Independent rerun exit 0: main compile 0 and test compile 0; all source files compiled with Java release 21, including integration sources. Results recorded in `verifier-compile.log`. |
| Focused | `python3 /tmp/moovpark-executive-financial-currency-check/run.py com.moovpark.moovparkbackend.services.executive.impl.ExecutiveFinancialCurrencyTest` | 21 passed, 0 failed, 0 skipped (`focused.log`). |
| Broad financial/issuance/executive | `python3 /tmp/moovpark-executive-financial-currency-check/broad.py` | Independent rerun exit 0: 437 passed, 0 failed, 0 skipped across 42 classes (`verifier-broad.log`). Focused 21 included. |
| Actual annotation SQL | `python3 /tmp/moovpark-executive-financial-currency-check/sql.py` | Independent rerun exit 0, exact fixture assertions pass on PostgreSQL single-user mode, transaction rolled back. No application connection or live database touched. |
| Spring attempt | `python3 /tmp/moovpark-executive-financial-currency-check/run.py com.moovpark.moovparkbackend.security.ExecutiveFinancialCurrencyIT` | Recorded attempt exit 1: 3 failed at context startup, 0 passed, 0 skipped. Socket restriction is an execution limitation, not an assertion pass (`integration.log`). |

**Test integrity:** existing regression sources preserved byte-for-byte against the pre-feature hash manifest. New focused class adds 21 JUnit invocations and new integration class adds 3. Broad baseline excludes the new focused class: 416 invocations; after slice: 437. No removed tests or weakened existing assertions found. Integration failures are not silently skipped or included in successful offline totals.

## Discrimination sensor

Critical financial paths receive six Java behavior mutations plus six SQL mutations. Every mutation changes only scratch copies or extracted SQL. No source mutation, stash, Git worktree mutation, or temporary real-tree replacement occurred.

Java scratch sources and logs: `sensor/<mutation>/` beneath harness root. Each mutant compiled successfully and then ran the 21-test focused class with scratch bytecode first on the classpath. Each run exited 1 with actual JUnit test failures, excluding compile-error kills.

| Mutation | Source location | Result |
| --- | --- | --- |
| Bypass debt currency condition | `src/main/java/com/moovpark/moovparkbackend/services/executive/metrics/ReceivableMetricProvider.java:51` | Killed |
| Ignore debt multiple groups | same file, line 51 | Killed |
| Bypass payroll evidence guard | `src/main/java/com/moovpark/moovparkbackend/services/executive/metrics/StaffCostRatioMetricProvider.java:31` | Killed |
| Bypass ratio revenue evidence guard | same file, line 33 | Killed |
| Ignore ratio multiple groups | same file, line 61 | Killed |
| Change debt error to WRONG_ERROR | `src/main/java/com/moovpark/moovparkbackend/services/executive/metrics/ReceivableMetricProvider.java:53` | Killed |

SQL sensor executes the same fixture assertions against mutated evidence statements while keeping amount aggregates as independent controls.

| Mutation | Repository query | Result |
| --- | --- | --- |
| Debt strict end becomes inclusive | `src/main/java/com/moovpark/moovparkbackend/repositories/TuitionChargeRepository.java:159` | Killed |
| Exclude nonpositive debt amounts | same query | Killed |
| Include unselected sibling branch | same file, line 158 | Killed |
| Remove LOCKED payroll status | `src/main/java/com/moovpark/moovparkbackend/repositories/PayrollItemRepository.java:79` | Killed |
| Exclude nonpositive payroll items | same query | Killed |
| Exclude exact payroll end boundary | same file, line 80 | Killed |

**Result:** 12 injected, 12 killed, 0 survived. Machine records: `verifier-sensor-results.json` and `verifier-sql-results.json`. SQL engine errors contain the fixture's explicit raised exceptions.

**Isolation:** captured `verifier-before-status.txt` and SHA-256 of every real `src` file before the Java sensor. After all six Java mutations, exact hashes and porcelain matched. An independent comparison with the original pre-feature hash manifest found only the four planned existing Java sources changed and zero deleted files; all prior source/test work remains intact. Orchestrator document edits occur outside the source hash set. The verifier writes only this report in the repository.

## Code quality and boundaries

| Check | Finding |
| --- | --- |
| Minimum change and scope | Two evidence queries and provider-local guards; no new writer, migration, schema, DTO, frontend or money calculation. |
| Existing patterns | Uses existing BusinessException/advice, repository projection shape, scope and transaction declarations. |
| Preserved semantics | Amount aggregates and ratio formulas unchanged; no amount-sign filtering in evidence; current debt is stock before end rather than a report-period flow. |
| Comments and surrounding work | Existing comments retained; manifest proves unrelated existing source/test files unchanged. |
| Assertion quality | Exact values, exact codes, negative verification before aggregates, query fixtures, real async propagation and transaction metadata assertions. |
| Per-layer coverage | Provider happy/missing/invalid, SQL scope/date/status/sign, route error and existing happy/error regressions measured. Full Spring/security wiring remains unverified. |
| Every new test claimed | Snapshot/zero AC1; invalid/mixed debt AC2; ratio values AC4; invalid/mixed ratio AC5; metadata AC6; four HTTP route cases AC7; all three IT cases AC1/2/5/7/8. Fixtures cover AC3/6. |
| Project guidelines | User-provided AGENTS instructions and `coding-guidelines` applied: surgical scope, preservation and evidence-backed results. |

No fix tasks, surviving mutants, spec-precision gaps, or SPEC_DEVIATION markers found in this slice. No lesson is added for a clean offline PASS. The known context restriction has no runtime acceptance credit and is already explicit in AC8.

## Traceability recommendation

FINCURRENCY-01 and FINCURRENCY-02: verified for bounded provider/SQL behavior. FINCURRENCY-03: verified for standalone HTTP and specified offline checks/integration attempt. Keep the Spring runtime restriction explicit when updating requirement status. No deployment, commit, remote action, real database mutation or full C11/C12 closure follows from this report.
