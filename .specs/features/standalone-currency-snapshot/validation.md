# Standalone issue currency verification

Date: 2026-10-24. Branch: `audit/sprint1-p0`, based on `28a53344`.
Scope: V105 standalone counter-pass currency only. Pre-existing executive,
settlement, and royalty guard work remains in the shared working tree.

## Verdict

Implementation and bounded offline checks pass. The continuation agent reviewed
code, criteria, and assertions; this is not an independent verifier report.
Independent review and Spring runtime acceptance remain pending. No commit,
push, deployment, or production data change occurred.

## Measured gates

| Gate | Result |
| --- | --- |
| Full main and test compilation | PASS: Java 21 `javac -parameters`, Lombok 1.18.36, cached dependencies; both exit 0. |
| Focused new unit tests | PASS: 17/17 in `StandaloneCurrencyTest`, no skipped/aborted cases. |
| Financial and issuance regression | PASS: 416/416 across 41 classes, no skipped/aborted cases. Includes all 17 focused cases, not an additional 17. Covers authorization, bundled issuance, top-ups, session lots, tuition credit, revenue, executive metrics, settlements, and royalty. |
| Actual V105 SQL | PASS: PostgreSQL 16.15 single-user; actual migration between the pre-V105 fixture and assertions, isolated schema in a transaction, rolled back afterward. |
| Java fault injection | PASS: all five isolated mutations detected by unchanged standalone tests; source hashes unchanged afterward. |
| SQL fault injection | PASS: omitting the immutability trigger makes the unchanged fixture fail with `Expected currency rejection`. |
| Spring integration | BLOCKED: two `StandaloneCurrencyIT` cases fail application context initialization before assertions. Embedded PostgreSQL cannot open sockets: `java.net.SocketException: Operation not permitted`. No JPA, Flyway, security, rollback, or isolation runtime credit. |

The first SQL rerun reused a populated temporary database and correctly failed
on existing objects. The measured successful rerun uses a fresh transactional
schema, not altered production migration SQL. The runner checks process status,
SQL errors, and the success sentinel; a printed sentinel alone is insufficient.

## Acceptance mapping

Paths below are under `src/test/java/com/moovpark/moovparkbackend/` unless noted.

| Criterion | Evidence |
| --- | --- |
| AC1: same selected price and currency, count, locale | `services/impl/StandaloneCurrencyTest`: `sessionSaleCopiesSelectedConfigCurrencyIntoKeyAndExplicitPurchase`, `batchRetainsCountAndSingleSelectedCurrency`, and two locale cases assert USD on a VN branch, unchanged amount/count, one selected configuration, explicit priced PURCHASE overload, and USD/IDR under Turkish locale. Root persistence is covered by a compiled but runtime-blocked integration case. |
| AC2: reject invalid paid currency, retain free and eligibility behavior | Seven `invalidPaidConfigFailsBeforeMoneyOrKeyPersistence` cases assert exact error code and no key/lot/revenue persistence; `freeUnknownIssueKeepsZeroAmount` checks zero/NULL. Existing `MoovPassIssuePolicyTest`, `MoovPassBundledIssueTest`, and authorization regression cases pass unchanged. |
| AC3: revenue uses snapshot, legacy remains unknown | Two `standaloneRevenueUsesSnapshotAndPreservesCommissionScopeAndCustody` cases assert USD/NULL, gross 100, split 10/90, root 1, branch 2, and custodian 2. `revenueStillSkipsRepeatedAndNonpositiveKeys` checks idempotency and zero/missing price. |
| AC4: fee uses key evidence, never current config | `royaltyUsesKeyEvidenceDespiteCurrentConfigAndCountry` asserts USD/base 100/fee 5 despite VN and a changed VND/999 config. `keyWithCurrencyButWithoutIssuePriceDoesNotTurnConfigIntoEvidence` asserts unknown currency and `ROYALTY_CURRENCY_REVIEW_REQUIRED`. Existing calculator/currency tests cover legacy NULL, mixed evidence, and bundled/guest exclusions. |
| AC5: schema compatibility and preservation | `src/test/resources/revenue/standalone-currency-fixture.sql`, actual `V105__standalone_issue_currency.sql`, then `standalone-currency-assert.sql`: old amount/balance/code/NULL preserved; old INSERT works; malformed codes rejected; all currency transitions rejected; same-code and unrelated balance updates allowed. |
| AC6: gates and honest runtime status | Both compilation gates, focused/broad JUnit, PostgreSQL fixture, mutation logs, and failed Spring context attempt are recorded above. |

## Isolated mutations

Each Java mutation compiles into a separate temporary directory placed first
on the test classpath. Repository sources and existing assertions are unchanged.
Compilation failures do not count as detected behavior regressions.

1. Store VND on the new key instead of selected USD: detected.
2. Send VND to PURCHASE instead of selected USD: detected.
3. Remove issuance currency validation: detected.
4. Write standalone revenue as VND instead of key snapshot: detected.
5. Return VND for key fee accrual instead of key evidence: detected.
6. Omit V105 immutability trigger in a temporary SQL copy: detected.

## Reproduction and logs

Local fallback harness: `/tmp/moovpark-standalone-currency-check/`.
The directory is temporary; repository test sources and SQL fixtures are durable.

```bash
python3 /tmp/moovpark-standalone-currency-check/setup.py
python3 /tmp/moovpark-standalone-currency-check/run.py \
  com.moovpark.moovparkbackend.services.impl.StandaloneCurrencyTest
python3 /tmp/moovpark-standalone-currency-check/broad.py
python3 /tmp/moovpark-standalone-currency-check/sql.py
python3 /tmp/moovpark-standalone-currency-check/mutations.py
python3 /tmp/moovpark-standalone-currency-check/run.py \
  com.moovpark.moovparkbackend.security.StandaloneCurrencyIT
```

Logs: `compile.log`, `main-compile.log`, `test-compile.log`, `focused.log`,
`broad.log`, `broad-classes.txt`, `sql.log`, `mutations.log`,
`mutation-results.json`, `sql-mutation.log`, and `integration.log`.
No successful Gradle build is claimed. The fallback uses cached dependencies
and JUnit Launcher with a Byte Buddy agent; headless JVM supports XLSX tests.

On a socket-enabled development/CI host, run the repository's normal Gradle
integration task with `StandaloneCurrencyIT` and financial regressions. Successful
Spring context initialization, Flyway migration, JPA persistence, and rollback
assertions are still required before release. Keep financial writes paused
during schema/binary rollout as documented in `docs/CURRENCY_C11.md`, part 7.
