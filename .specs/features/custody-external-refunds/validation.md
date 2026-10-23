# Validation: C12/A11-04 outside-refund custody — PASS

**Date:** 2026-10-23

**Verifier:** independent verifier sub-agent; implementation author and verifier differ.

**Spec:** `.specs/features/custody-external-refunds/spec.md`

**Diff range:** uncommitted bounded custody correction against the preceding C12 work, within the working tree based on `1b901ea105e9b1c8e7138c84729cd892c8f10452`. Earlier C8/C12 edits coexist in the tree and are not newly attributed to this correction.

**Verdict: PASS for the bounded outside-refund query correction.** All six acceptance criteria have evidence at the specified query, compilation, unit-test, or source-review layer. PostgreSQL executes the mechanically translated current query annotations successfully. Eleven isolated behavior faults fail financial assertions. This verdict does not claim successful Spring/JPA, API, or live settlement integration: all 38 attempted integration cases fail during context setup because socket creation is forbidden.

## Scope and completion

The production behavior change is confined to the two custody predicates in `RevenueLedgerRepository`: retain the excluded-type default, then admit `ENROLLMENT_REFUND` only when `sourceRefId` matches an `EnrollmentExit.id` with `REFUNDED_OUTSIDE`. Parentheses keep this alternative inside the existing root/branch/date constraints. Repository signatures and callers remain compatible. Settlement and response comments explain the exception.

The regression additions are two `CustodyExternalRefundIT` cases and transaction-local SQL fixture/assertion files. The older net-revenue fixture supplies empty exit `id`/`outcome` columns so the updated correlated query can run without inventing payout history. No new migration, financial data rewrite, refund action, commit, or deployment belongs to this correction.

| Deliverable | Result |
| --- | --- |
| Root and branch payout predicate, linked-exit evidence, regression fixture | Complete; actual current queries pass independent PostgreSQL execution. |
| Compilation, financial regressions, independent outcome and fault checks | Complete at available layers; blocked integration execution is recorded below. |

## Spec-anchored acceptance criteria

| AC | Spec-defined outcome | Assertion and source evidence | Result |
| --- | --- | --- | --- |
| 1 | Receipt `1000` and verified outside payout `-400` produce `600` at the original custodian in both queries. | `src/test/resources/revenue/custody-refund-fixture.sql:9` supplies the receipt and line 10 the matching payout. `src/test/resources/revenue/custody-refund-assert.sql:2` requires root `(branch_id=2,custodian=1,gross=600)` and line 3 requires branch `(custodian=1,gross=600)`. `src/test/java/com/moovpark/moovparkbackend/services/executive/CustodyExternalRefundIT.java:26` and line 33 assert exactly `"600"`. Both SQL assertions passed against independently extracted current annotations. | PASS at PostgreSQL query layer; JPA case is context-blocked. |
| 2 | Tuition credit, wallet credit, missing/unknown exit evidence, and logical registration/event reversals preserve exclusion; custody stays `600`. | `src/test/resources/revenue/custody-refund-fixture.sql:11` through line 16 supply `-200`, `-50`, two `-30` unknown/orphan rows, and both logical reversals. Reversal source references deliberately collide with verified exit ID `1`. The same exact `600` assertions at `src/test/resources/revenue/custody-refund-assert.sql:2` pass with every row present. `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:302` and line 321 require the refund source type; lines 303–304 and 322–323 require matching exit identity and outside outcome. Classification, identity, and source-guard faults are killed. | PASS. |
| 3 | Refund-only posting period reports `-400`, preserving earlier history. | `src/test/resources/revenue/custody-refund-assert.sql:15` and line 16 require root and branch `gross=-400` for September 20. `src/test/java/com/moovpark/moovparkbackend/services/executive/CustodyExternalRefundIT.java:42` and line 46 assert exactly `"-400"`. Both extracted queries passed independently with the receipt outside the selected period. | PASS at PostgreSQL query layer. |
| 4 | Preserve root, branch, custodian, date, NULL-custodian, and source-type boundaries. | `src/test/resources/revenue/custody-refund-assert.sql:6` requires NULL-custodian `50` in both views; line 10 requires exactly three root groups and two branch groups; lines 11–12 forbid foreign branch `8` and require sibling branch `3` to remain `200`. `src/test/resources/revenue/custody-refund-fixture.sql:21` supplies foreign-root rows, line 23 root-own revenue, and line 24 an out-of-period payout. Repository lines 299–305 and 319–324 retain scope and date predicates around the parenthesized alternative. Eleven sensor faults confirm these financial/boundary assertions discriminate. | PASS. |
| 5 | Revenue summary/contributions/churn/posted sessions retain behavior; frozen settlements use snapshots; query signatures/excluded-type callers remain compatible. | `src/test/resources/revenue/net-revenue-assert.sql:3`, line 7, and line 17 assert signed matrix/trend, contribution/summary totals, and churn `1`; the six-current-query regression suite passed with zero SQL errors. `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:49` asserts `POSTED_SESSION_VALUE`, line 50 exact amount `600000`, and line 59 posting-period correction `-100000`; this class is in the passing 327-unit gate. `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementServiceImplTest.java:351` through line 353 assert CLOSED snapshot status, seller gross `10000000`, and net transfer `9300000` despite changed live ledger values. An independent run passes all 25 settlement units. `src/main/java/com/moovpark/moovparkbackend/services/impl/SettlementServiceImpl.java:140`, line 176, and line 215 retain snapshot branches/reader. Repository signatures at lines 308 and 327 compile unchanged. | PASS for preservation at source/unit/query layers; no live settlement integration claim. |
| 6 | No migration, history rewrite, refund initiation, or conversion of missing evidence into a verified payout. | The changed queries are SELECT-only at `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:297` and line 317. Their correlated checks at lines 303 and 322 cannot match absent exits, and their outcome equality rejects NULL. `src/test/resources/revenue/custody-refund-assert.sql:19` checks fixture row counts remain `16` ledger / `7` exits. Query source review supplies the no-write evidence; row counts alone would not prove content preservation. Fixtures use temporary tables at `src/test/resources/revenue/custody-refund-fixture.sql:1` and line 5, with runner BEGIN/ROLLBACK. No correction-specific production DDL or writer/API changes exist. | PASS within the bounded change. |

The shared-reader conclusion follows actual call paths: revenue uses `custodyByBranchComplex` and `custodyZone` at `RevenueLedgerServiceImpl.java:753` and line 783; settlement uses the same methods at `SettlementServiceImpl.java:105` and line 199. Each supplies the existing `REVERSAL_TYPES`. This is stronger than merely counting method references, but still does not establish runtime end-to-end behavior.

## Gate evidence

| Gate | Evidence | Result |
| --- | --- | --- |
| Full main and test Java compilation | `/tmp/moovpark-custody-refund/check-java.py`, `compile-main.log`, `compile-test.log` | Both compilation stages exited 0. This is cached-classpath `javac` compilation, not a Maven lifecycle build. |
| Financial unit regression gate | `/tmp/moovpark-custody-refund/unit.log` | 327 found, 327 started, 327 successful, 0 failed/skipped. This includes the previous 302 financial units and 25 existing settlement units. |
| Independent settlement regression run | `/tmp/moovpark-custody-refund-verifier/settlement-units.log` | 25 found, 25 successful, 0 failed/skipped; overlaps the 327 count. |
| Independent current-query baseline | `python3 /tmp/moovpark-custody-refund/verify-sensor.py`; `/tmp/moovpark-custody-refund-verifier/baseline.sql`, `baseline.log` | Both annotations, monthly and refund-only windows, pass with zero SQL errors. Only entity/property/enum names and fixed query parameters are mechanically translated. |
| Prior C12 current-query preservation suite | `python3 /tmp/moovpark-net-revenue/check-sql.py` | Six actual methods executed; PostgreSQL exit 0, zero SQL errors, expected pass marker present. |
| Spring/JPA integration attempt | `/tmp/moovpark-custody-refund/integration.log` | 38 found/started, 0 successful, 38 context failures, 0 skipped. Root cause is `java.net.SocketException: Operation not permitted` before assertions. Previous 36 cases plus 2 new custody cases are present; no tests were deleted or disabled. |

The author's pre-fix query execution failed the expected `600` assertion in `/tmp/moovpark-custody-refund/sql-before.log`; the independent current-query baseline passes. PostgreSQL single-user mode sometimes returns process exit 0 for assertion errors, so the independent sensor explicitly inspects ERROR/FATAL/PANIC output and accepts kills only from expected financial assertions.

## Discrimination sensor

The verifier copied the local PostgreSQL data directory and extracted the actual two annotation strings into `/tmp/moovpark-custody-refund-verifier/actual-queries.json`. Every fault changes one scratch query only. Fixture and assertions remain unchanged. No real source file or git state is mutated.

| Fault | Production source | Observed assertion | Result |
| --- | --- | --- | --- |
| Root: classify tuition credit as outside | `RevenueLedgerRepository.java:304` | Expected custody `600` fails | Killed |
| Branch: accept any non-NULL exit outcome | `RevenueLedgerRepository.java:323` | Expected custody `600` fails | Killed |
| Root: match constant exit ID instead of source reference | `RevenueLedgerRepository.java:303` | Expected custody `600` fails | Killed |
| Branch: remove refund source-type guard | `RevenueLedgerRepository.java:321` | Expected custody `600` fails on colliding reversal references | Killed |
| Root: remove root predicate | `RevenueLedgerRepository.java:299` | Root/branch scope assertion fails | Killed |
| Branch: remove branch predicate | `RevenueLedgerRepository.java:319` | Expected custody `600` fails | Killed |
| Root: remove date predicate | `RevenueLedgerRepository.java:305` | Expected custody `600` fails | Killed |
| Branch: remove date predicate | `RevenueLedgerRepository.java:324` | Expected custody `600` fails | Killed |
| Root: drop NULL custodians | `RevenueLedgerRepository.java:300` | Unknown-custodian `50` assertion fails | Killed |
| Branch: drop NULL custodians | `RevenueLedgerRepository.java:319` | Unknown-custodian `50` assertion fails | Killed |
| Root: admit root-own sales | `RevenueLedgerRepository.java:300` | Root group/scope assertion fails | Killed |

**Sensor result:** 11 injected, 11 valid behavior failures, 11 killed, 0 survived. No syntax or setup failure counts as a kill. Individual `.sql`/`.log` files and `results.json` remain in the scratch evidence directory. Real-tree porcelain matched byte-for-byte before/after the sensor, and the production repository source SHA-256 stayed unchanged. These assertions are enforced by the sensor script.

## Quality and limits

The correction uses existing query parameters, enum outcomes, and source references. It adds no schema, dependency, abstraction, new behavior outside this payout classification, or speculative history repair. Each new test targets AC1–4 or summary preservation in AC5. No test assertions were weakened. Applied project instructions and `coding-guidelines` require a narrow change and outcome evidence; the reviewed correction follows both.

No product defect, surviving mutant, or spec-precision gap was found in this bounded correction. Therefore no failure lesson or fix task is created. The pre-existing socket restriction is a recorded execution limit, not a passing integration result. Full cash accounting, reused-credit custody, currency correctness, settlement policy, historical repair, and closed-period recalculation remain outside this verdict.

Requirement mapping: `CUSTODYREFUND-01` is verified at the PostgreSQL query layer; `CUSTODYREFUND-02` is verified through compilation, existing unit assertions, shared-reader/source inspection, and the prior query regression. Spring/JPA/API/live-settlement runtime proof remains unavailable in this environment.
