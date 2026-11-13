# Executive revenue currency verification

**Verdict:** PASS for offline acceptance; HTTP/JPA/isolation runtime pending.
**Profile:** light, plus the spec-required isolated mutation review.
**Diff:** working tree against `28a533443d12554c9b15d376fd6988ccec287a89`.
**Round:** 1, full.
**Verifier:** independent sub-agent; no production/test edits or commits.

The verifier opened the entire checklist and spec. There is no UI binding source,
set-coverage table, or test-policy section. Those profile steps do not apply.
The spec explicitly leaves runtime acceptance pending when integration startup is
blocked; this verdict does not turn a failed context startup into a passing test.

## Checks

Paths in this table are repository-relative. `Unit` means
`src/test/java/com/moovpark/moovparkbackend/services/executive/impl/ExecutiveRevenueCurrencyTest.java`.
Every named unit test ran successfully in the independent focused invocation.

| Check | Located assertion and result |
| --- | --- |
| C1 | Unit:56 `assertThat(result.currencyCode()).isEqualTo("USD")`; :60–62 `containsExactly` specifies Beta empty then Alpha monthly 60. `usdEvidenceLabelsSignedMonthlyRevenueAndPreservesSeriesPayload` passed. The SQL assertion at `src/test/resources/revenue/executive-currency-assert.sql:26` independently requires signed 60 from real +100/-40 fixture rows. PASS offline. |
| C2 | Unit:84–85 and :92–93 require the exact BusinessException via helper :239–240 and `never()).revenueTrend(...)`; both cases of `mixedKnownOrNullEvidenceStopsBeforeRevenueAggregate` and `nullOnlyEvidenceCannotBeTreatedAsEmpty` passed. :203–204 assert status 400 and exact errorCode in `currencyReviewRetainsExactHttpStatusAndCode`, which passed. SQL :6–15 retains NULL, zero and fully reversed evidence. PASS service/advice/SQL; HTTP transport remains pending. |
| C3 | Unit:110, :119, :129, :138 verify own-branch, CENTER, COMPLEX and deduplicated selection query arguments. All four corresponding scope methods passed. Unit:145 verifies no revenue access for a forbidden request. SQL :2–4, :17–23 checks selected scope, root-own sales and empty selection; fixture :7–8 supplies exact inclusive bounds, :16–18 excluded dates/other root. PASS offline; Hibernate binding remains pending. |
| C4 | Unit:99 `assertThat(result.currencyCode()).isNull()` and :100 exact named empty series. `emptyLedgerKeepsNamedEmptySeriesAndNoCurrency` passed. PASS. |
| C5 | Unit:161–164 asserts VND, DAY and rating 4.5 with no revenue interactions; :176–178 asserts VND, signed count 3 and no currency query; :189–196 asserts VND, MONTH and ratio 25 with no currency query. All three preservation methods passed. Unit:143–152 preserves forbidden/unsupported failures before revenue access. Three cases of `requestedBucketsAndPointValuesStayUnchanged` also passed. PASS. |
| C6 | Unit:211–214 asserts the transaction exists, readOnly=true, REQUIRES_NEW and REPEATABLE_READ; `trendDeclaresIndependentReadOnlyRepeatableReadSnapshot` passed. Author compile logs show all main/test Java compile exit 0, and the verifier independently executed compiled proofs. Source diff introduces no financial writes. PASS declaration/offline gate; actual isolation remains pending. |

## Independent gates

- `python3 /tmp/moovpark-executive-currency-check/verify-run.py` with both
  executive service test classes: **31 passed, 0 failed, 0 skipped**. Named test
  identifiers and statuses are in `verifier-focused.log`.
- Same launcher with all 24 classes in `unit-classes`, using
  `JAVA_TOOL_OPTIONS=-Djava.awt.headless=true`: **266 passed, 0 failed, 0 skipped**.
  Each executed identifier is in `verifier-units.log`.
- `python3 /tmp/moovpark-executive-currency-check/sql.py`: PostgreSQL 16.15
  single-user returned `Executive currency fixture passed`, no SQL errors.
  Both actual repository annotations were extracted; only parameters were bound
  to SQL literals. `verifier-sql.log` records the independent rerun.
- `git diff --check`: exit 0.
- Author integration attempt inspected in `integration.log`: 16 discovered,
  16 context-initialization failures, no successful integration assertion.
  EmbeddedPostgres fails with `java.net.SocketException: Operation not permitted`.
- Author Gradle gate inspected in `gradle.log`: wrapper cannot create
  `gradle-8.14-bin.zip.lck` in read-only `/home/dat-tran/.gradle`.

## Spec-required discrimination sensor

Five isolated mutations, five detected, zero surviving. Light profile does not
require this step; the spec execution plan explicitly does. Scratch Java variants
compiled before the narrow covering test ran. Query variants executed actual
annotation extraction against PostgreSQL and failed the intended SQL assertion.

| Mutation | Location | Detection |
| --- | --- | --- |
| Remove NULL singleton rejection | `ExecutiveDashboardServiceImpl.java:228` | `nullOnlyEvidenceCannotBeTreatedAsEmpty` fails its exact exception assertion. |
| Return VND for valid USD evidence | Same file :232 | `usdEvidenceLabelsSignedMonthlyRevenueAndPreservesSeriesPayload` fails USD assertion. |
| Replace REPEATABLE_READ with READ_COMMITTED | Same file :201 | `trendDeclaresIndependentReadOnlyRepeatableReadSnapshot` fails isolation assertion. |
| Remove root filter from currency query | `RevenueLedgerRepository.java:50` | SQL :2–4 raises the selected-evidence scope assertion. |
| Make lower date bound exclusive | Same file :52 | SQL :2–4 raises the inclusive-bound assertion. |

Evidence lives under `/tmp/moovpark-executive-currency-check/verifier-sensor`.
`before.json` and `after.json` have identical SHA256 hashes for every shared source
and test resource. Scratch Java sources/classes were discarded after execution.
Initial SQL sensor classification read truncated stdout and mislabeled both SQL
kills; full PostgreSQL `sql.log` contains the intended `ERROR:` for each variant.
The corrected result and reason are in `assessment.json`; neither variant survived.

## Remaining runtime proof

Run the six new `ExecutiveRevenueCurrencyIT` cases and the ten existing repository
and summary cases where sockets are permitted. Verify HTTP serialization, native
JPA parameter binding, and actual snapshot isolation. No code defect or missing
offline criterion was found within this bounded guard. No push, deployment,
production migration, historical rewrite, or commit occurred.
