# Settlement currency guard validation

## Validation: PASS (offline)

- Date: 2026-10-23.
- Spec: `.specs/features/settlement-currency-guard/spec.md`.
- Reviewed diff: `460b97dc..68c48706`.
- Verifier: independent sub-agent; no production or test edits.
- Result scope: source review, compiled unit execution, extracted-query PostgreSQL assertions, and isolated discrimination tests passed. Spring HTTP, JPA binding, transaction isolation, and rollback execution remain unproven. The spec explicitly requires an attempted runtime gate and records this limitation; this verdict does not claim runtime acceptance.

## Gate evidence

The execution plan has no separate tasks file. Its gate is Java compilation, affected units, actual-query offline SQL, and attempted runtime integration.

| Check | Independently observed result |
| --- | --- |
| `python3 /tmp/moovpark-settlement-check/setup.py` | All main and test Java sources compiled; exit 0 for each. Existing deprecation/removal warnings remain. |
| `python3 /tmp/moovpark-settlement-check/run.py com.moovpark.moovparkbackend.services.impl.SettlementCurrencyTest com.moovpark.moovparkbackend.services.impl.SettlementServiceImplTest` | 46 passed, 0 failed, 0 skipped: 21 new cases plus 25 existing settlement cases. |
| Same launcher, 20 classes listed in `/tmp/moovpark-settlement-check/unit-classes` | 226 passed, 0 failed, 0 skipped after full compilation. Earlier author count 225 was stale; final measurement is 226. |
| `python3 /tmp/moovpark-settlement-check/sql.py` | PostgreSQL 16.15 single-user backend returned `Settlement currency fixture passed`; exit 0, no SQL errors. |
| Same Java launcher with `SettlementCurrencyIT`, `P3SettlementRouteIT`, and `RevenueCurrencySummaryIT` | 27 discovered, 27 context-initialization failures, 0 successful. Root cause: `java.net.SocketException: Operation not permitted` while initializing EmbeddedPostgres. No integration assertion ran. |
| `bash ./gradlew test --tests '*SettlementCurrencyTest' --tests '*SettlementServiceImplTest' --offline` | Blocked before Gradle execution: wrapper `.zip.lck` under read-only `/home/dat-tran/.gradle`. Direct `./gradlew` also lacks execute permission. Cached `javac`/JUnit execution is the measured fallback, not a successful Gradle gate. |
| `git diff --check 460b97dc..68c48706` | Exit 0. |

Evidence logs are under `/tmp/moovpark-settlement-check`: `main-compile.log`, `test-compile.log`, `verifier-focused.log`, `verifier-final-units.log`, `sql.log`, and `verifier-integration27.log`. Temporary logs are local evidence, not committed artifacts.

Test integrity: existing tests were not edited or removed in this diff. Existing settlement baseline has 25 cases; final focused gate has 46, a delta of +21. The new test has 18 methods, including three parameterized methods with two cases each. Nine integration methods were added. Broader financial tests are regression checks outside the new-test diff surface.

## Spec-anchored acceptance criteria

Paths below are repository-relative. Every cited unit assertion executed successfully. Integration citations identify intended assertions only and receive no runtime credit.

| AC | Spec-defined outcome | Exact assertion evidence | Assessment |
| --- | --- | --- | --- |
| 1 | VN partner with USD ledger: gross 100, commission 7, root custody 100, net transfer 93, currency USD. | `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementCurrencyTest.java:61` asserts `report.currencyCode()).isEqualTo("USD")`; lines 64–67 assert gross `100`, commission `7`, custody `100`, net `93`. Lines 69–74 retain custody, direction `ROOT_PAYS_BRANCH`, status `OPEN`. Root report lines 107–111 also assert USD, own gross `25`, seller gross `100`, commission `7`, net `93`. | PASS offline. |
| 2 | Mixed or NULL evidence throws `BusinessException` with `SETTLEMENT_CURRENCY_REVIEW_REQUIRED`; advice returns 400 and that code. Zero/negative rows cannot bypass review. | `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementCurrencyTest.java:86`, lines 94, 123, 132, 168, 178, 223 invoke helper at line 323: `isInstanceOfSatisfying(BusinessException.class, ... getErrorCode()).isEqualTo("SETTLEMENT_CURRENCY_REVIEW_REQUIRED")`. Line 224 asserts `never()).save(any())`. Lines 278–279 assert status `400` and exact `errorCode`. `src/test/resources/revenue/settlement-currency-assert.sql:3` asserts USD count `2` despite +100/-100; line 4 asserts zero VND count `1`; lines 5–7 retain NULL rows. | PASS offline service/advice/SQL; HTTP transport remains unexecuted. |
| 3 | Frozen amounts/currency dominate live history. Root combines frozen, unclosed live, and root-own evidence, excluding live frozen evidence and self-operated zones. | `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementCurrencyTest.java:140` asserts frozen USD; lines 141–145 assert gross `80`, commission `5`, net `75`, `CLOSED`, and `verifyNoInteractions(ledger)`. Lines 157–159 assert root USD/gross `80`/net `75` despite NULL/VND live rows for frozen branch. Lines 168, 178 reject incompatible frozen/frozen and frozen/live units. Lines 190–192 assert USD, only `BRANCH`, net `93` when excluded self-operated evidence is VND. Lines 118–123 reject incompatible root-own evidence. | PASS offline. |
| 4 | Nonempty close stores USD ledger currency and unchanged money. Empty open report has NULL currency and zeros. Empty close stores configured VND zero snapshot. | `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementCurrencyTest.java:206` asserts captured saved currency `USD`; lines 207–213 assert `100`, `7`, `100`, `93`, root `1`, branch `2`, status `CLOSED`. Lines 230–234 assert NULL/zero open branch fields; lines 241–244 assert NULL/zero/empty root. Lines 253–255 assert saved VND/gross zero/net zero. | PASS offline. |
| 5 | Queries preserve complex/zone scope, inclusive month bounds, NULL, zero/negative rows, and separate root zone/currency groups. | `src/test/resources/revenue/settlement-currency-assert.sql:2` asserts exactly `5` root groups; lines 3–7 require `(2,USD,2)`, `(2,VND,1)`, `(3,NULL,1)`, `(NULL,SGD,1)`, `(NULL,NULL,1)`. Lines 10–12 require exactly `2` branch groups, USD count `2`, VND count `1`. Lines 15–16 require empty complex `99`. Input rows at `src/test/resources/revenue/settlement-currency-fixture.sql:7` and line 8 are exactly lower/upper bounds; lines 13–15 contain excluded next-month, prior-month, and another-complex currencies. These assertions ran against queries extracted from the actual repository JPQL, with only entity/column/parameter translation. | PASS offline SQL semantics. Hibernate parsing/binding remains unexecuted. |
| 6 | Three public entry points declare independent `REQUIRES_NEW`/`REPEATABLE_READ`; only read method is read-only. Scope/status/frozen money remain unchanged; failed returned root report rolls back writes. | `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementCurrencyTest.java:262` asserts reader `readOnly=true`; lines 268–270 assert all three methods have `Isolation.REPEATABLE_READ`, `Propagation.REQUIRES_NEW`, writers `readOnly=false`. Existing scope/status/custody/frozen assertions in `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementServiceImplTest.java:313`, lines 338, 357, 371, 381, 393, 402, 421, 434, 500, 517, 528 remain unchanged and pass. Runtime intent: `src/test/java/com/moovpark/moovparkbackend/security/SettlementCurrencyIT.java:89` asserts no snapshot after failed close; lines 102–105 assert failed settle retains `CLOSED`, NULL `settledAt`, USD, net `75`. | PASS declaration/preservation checks. Transaction isolation and both rollback outcomes are NOT runtime-proven. |

No spec-precision gap found in this bounded guard. Transaction runtime proof is a known execution limitation, not inferred from annotation reflection.

## Reverse test necessity mapping

All new tests map to a criterion; no speculative or unrelated new cases were found.

| New unit method (`SettlementCurrencyTest.java`) | AC / necessity |
| --- | --- |
| `branchUsesUsdEvidenceAndKeepsAllMoneyFields`, line 58 | AC1; exact currency and all settlement money/direction fields. |
| `branchRejectsUsdMixedWithAnotherOrUnknownCurrency`, line 83, two cases | AC2; mixed known and known/NULL evidence. |
| `branchRejectsOnlyUnknownEvenWhenAmountsAreZero`, line 91 | AC2; sole NULL evidence cannot become an empty known report. |
| `rootCombinesSameCurrencyEvidenceIncludingItsOwnSales`, line 99 | AC1/3; root currency and own-sales value. |
| `rootOwnSalesCannotIntroduceUnknownOrDifferentCurrency`, line 118, two cases | AC2/3; NULL and different root-own units. |
| `rootRejectsDifferentCurrenciesAcrossOpenBranches`, line 127 | AC2/3; branch evidence alone creates relevant branch membership. |
| `branchUsesFrozenUsdAndNeverRecomputesEvidence`, line 136 | AC3; stored money/unit and zero ledger interactions. |
| `rootIgnoresChangedLiveCurrencyForFrozenBranch`, line 149 | AC3; frozen evidence excludes changed live units. |
| `rootRejectsFrozenCurrenciesThatCannotBeSummedTogether`, line 163 | AC2/3; incompatible frozen rows. |
| `rootRejectsFrozenCurrencyDifferentFromLiveBranch`, line 172 | AC2/3; frozen/live conjunction. |
| `rootExcludesSelfOperatedZoneCurrencyWithItsMoney`, line 182 | AC3; currency exclusion matches money exclusion. |
| `closeStoresLedgerUsdAndKeepsSettlementAmounts`, line 196 | AC4; captured snapshot payload values. |
| `closeRejectsAmbiguousEvidenceWithoutSaving`, line 219, two cases | AC2/4; reject before save. |
| `emptyOpenBranchHasNoInventedCurrency`, line 228 | AC4; NULL unit and zero amounts. |
| `emptyOpenRootHasNoInventedCurrency`, line 238 | AC4; root empty behavior. |
| `closingEmptyPeriodPreservesConfiguredZeroSnapshot`, line 248 | AC4; configured zero-snapshot exception. |
| `entryPointsDeclareIndependentRepeatableReadSnapshot`, line 259 | AC6; exact transaction declarations. |
| `currencyReviewRetainsExactHttpError`, line 275 | AC2; advice status/body contract. |

The nine new integration methods in `SettlementCurrencyIT.java` map respectively: line 24 to AC1/4; line 37 to AC2/4; line 50 to AC2/5; line 61 to AC3/5; line 72 to AC3; lines 84 and 93 to AC6 rollback; line 109 to AC4; line 120 to AC5 JPA grouping. They add necessary framework-level evidence once a socket-capable runtime is available; none passed here. SQL fixture and every SQL assertion map to AC2/5 boundary, grouping, and scope cases.

## Discrimination sensor

Financial-path expanded sensor: 19 valid mutations, 19 killed, 0 survived. Thirteen Java behavior mutations compiled separately with `javac` and shadowed only the affected class on the scratch classpath. Six repository-query mutations also compiled before their extracted SQL executed. Every SQL mutation produced the fixture's intended `RAISE EXCEPTION`, not a SQL syntax error. PostgreSQL single-user mode can exit 0 after an SQL error; the sensor explicitly inspected `ERROR:` and its assertion message.

| Mutation | Production location | Fault and observed detection |
| --- | --- | --- |
| J1 | `src/main/java/com/moovpark/moovparkbackend/services/impl/SettlementServiceImpl.java:209` | Remove NULL guard; sole-NULL rejection assertion fails. |
| J2 | Same file, line 209 | Remove multiple-unit guard; exact BusinessException assertions fail for mixed branch/root/frozen/close cases. |
| J3 | Same file, line 213 | Return VND for a known singleton unit; USD report/snapshot value assertions fail. |
| J4 | Same file, line 187 | Replace stored frozen branch unit with VND; frozen USD assertion fails. |
| J5 | Same file, line 139 | Include changed live evidence for frozen branches; valid frozen USD read now throws currency-review BusinessException. |
| J6 | Same file, line 139 | Exclude root-own evidence; root-own mixed/NULL rejection assertions fail. |
| J7 | Same file, line 332 | Always snapshot configured country currency; saved USD assertion fails. |
| J8 | Same file, line 213 | Return VND for empty evidence; branch/root NULL assertions fail. |
| J9 | Same file, line 141 | Drop stored frozen currencies from root evidence; frozen/frozen and frozen/live rejection assertions fail. |
| J10 | Same file, lines 84, 286, 345 | Replace REPEATABLE_READ with READ_COMMITTED; annotation value assertion fails. |
| J11 | Same file, line 119 | Omit branches discovered only through currency groups; mixed open/frozen-live rejection assertions fail. |
| J12 | Same file, line 134 | Disable self-operated exclusion; valid USD root report now throws currency-review BusinessException. |
| J13 | Same file, line 332 | Store USD instead of configured VND for empty close; VND snapshot assertion fails. |
| Q1 | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:40` | Remove complex scope; fixture root-group assertion fails. |
| Q2 | Same file, line 30 | Remove branch scope; fixture branch-group assertion fails. |
| Q3 | Same file, line 40 | Exclude NULL currency; fixture NULL-group assertion fails. |
| Q4 | Same file, line 40 | Keep only positive gross; fixture zero/negative-group assertion fails. |
| Q5 | Same file, line 40 | Make lower date bound exclusive; USD count `2` assertion fails. |
| Q6 | Same file, line 40 | Make upper date bound exclusive; USD count `2` assertion fails. |

J5 and J12 are valid behavior kills: previously successful report tests now throw the guard's exact domain exception. Initial machine classification recognized only assertion exception types; manual log inspection corrected these two classifications. Neither is a survivor or an environment failure. Final assessment is recorded in `/tmp/moovpark-settlement-check/verifier-sensor-assessment.json`.

Isolation was captured independently for both sensor batches: `git status --porcelain=v1` was empty before and after; SHA256 of every file under `src/main` and `src/test` matched exactly. Manifests are `verifier-sensor/before.json`, `after.json`, and equivalent `verifier-extra-sensor` files. Scratch Java sources/classes were deleted after execution. No stash, shared source edit, or commit occurred during verification.

## Financial and code-quality review

- Guard validates units before branch amount reads and before snapshot save. Root validation includes root-own sales, live unclosed branches, and stored frozen units. Zero and negative history still establish evidence.
- Frozen branch reports do not query the ledger. Root reports continue to read aggregate live money but use stored row amounts/unit for frozen branches. Mutations distinguish both requirements.
- Close and settle still return the root report inside their existing method transaction. The internal reader call is a Java self-call, so source review does not treat it as a separately proven reader transaction. `BusinessException` extends `RuntimeException`; runtime rollback remains pending framework execution.
- Configured VND on an empty closed snapshot participates in subsequent root checks, even with zero money. This can reject a later USD root report; the spec explicitly selects that behavior.
- Scope/status checks, custody and commission calculations, frozen amount fields, route permissions, and royalty behavior were not changed by this diff. Existing 25 settlement cases pass. No hidden financial defect found within this guard's diff surface.
- No new abstraction, migration, FX conversion, historical rewrite, or unrelated production edit was introduced. Guidelines applied: project `AGENTS.md` and `coding-guidelines/SKILL.md`.

## Remaining runtime proof

Run the 27 selected integration cases in an environment permitting sockets. In particular, verify HTTP 400 serialization, actual Hibernate query binding, actual transaction isolation, and durable rollback of close/settle after incompatible root evidence. Until then, those runtime outcomes have no passing execution evidence.

There are no surviving mutants, failed offline acceptance assertions, or spec-precision gaps requiring fix tasks. No lessons were recorded because this bounded offline review found no such failure signal.
