# Validation: C12 phase 1 signed net revenue — PASS

**Date:** 2026-10-23

**Spec:** `.specs/features/net-revenue-reporting/spec.md`

**Verifier:** independent agent; author and verifier are separate.

**Diff range:** uncommitted C12 changes against
`1b901ea105e9b1c8e7138c84729cd892c8f10452`. The workspace also contains
previous C8 changes; those are not a new C12 implementation surface.

**Result:** PASS for the bounded signed-revenue slice. No production correctness
defect found. Spring/JPA integration is unavailable in this sandbox; it has not
passed. This verdict uses source review, compiled unit tests, and the actual
annotated queries executed against isolated PostgreSQL. It does not certify
Hibernate binding, cash custody, earned revenue, or currency aggregation.

## Scope and arithmetic

The three changed revenue queries sum every signed `gross_amount` in the same
existing scope. The only changed query signature is the internal partner
breakdown exclusion argument. The caller uses the new signature. The payroll
provider suppresses current values and prior comparisons for nonpositive
revenue, as specified.

The branch fixture sums to
`2000000 - 1 + 300000 - 300000 - 200000 - 400000 + 400000 + 100000 + 50000 - 50000 + 50000 = 1949999`.
The prior period sums to `120000 - 20000 = 100000`. Root-own revenue adds
`700000`, and the sibling adds `300000`, so the root-wide summary and partner
contributions each total `2949999`. A visible fully reversed branch totals zero;
a branch with no rows stays absent. The root-wide summary includes siblings
because its existing scope is the whole root; executive queries enforce the
visible branch list.

## Acceptance evidence

All six criteria have evidence. Source citations are relative to the backend
root. Scratch paths identify executed verifier assertions, not repository tests.

| AC | Exact expected outcome | Assertion and source evidence | Result |
| --- | --- | --- | --- |
| 1 | `2000000 - 1 = 1999999` in revenue trend. | `src/test/java/com/moovpark/moovparkbackend/services/executive/ExecutiveTrendRepositoryIT.java:96`: `isEqualByComparingTo("1999999")`; the existing seed has the `-1` reversal at line 70. This IT is socket-blocked. Independently executed `/tmp/moovpark-net-revenue/verifier/independent-outcomes.sql:72` asserts `value=1999999` using the actual current `revenueTrend` query after retaining only those three seed rows. | PASS in PostgreSQL; JPA unavailable. |
| 2 | Branch matrix, trend, partner contribution, and summary each `1949999`; prior `100000`. Root-wide contributions and summary each `2949999`. | `src/test/resources/revenue/net-revenue-assert.sql:3` asserts matrix current/prior and trend; line 7 asserts partner branch and both root totals. `src/test/java/com/moovpark/moovparkbackend/services/executive/RevenueNetReportingIT.java:24` asserts current/prior, line 29 trend, line 32 zone summary, line 35 partner branch, and lines 37–38 equal root totals. Independently executed `/tmp/moovpark-net-revenue/verifier/independent-outcomes.sql:56` asserts zone summary `1949999`. | PASS in PostgreSQL; IT source matches spec. |
| 3 | Preserve root, visible branch, period, grouping, zero activity, and absent data. | `src/test/resources/revenue/net-revenue-fixture.sql:7` and line 8 hit exact period endpoints; lines 23–27 distinguish root-own, sibling, foreign root, future, and earlier rows. `src/test/resources/revenue/net-revenue-assert.sql:12` asserts only two matrix branches, absence of root/sibling/no-data/foreign branches, zero branch 4, and two trend groups. `/tmp/moovpark-net-revenue/verifier/independent-outcomes.sql:56` additionally asserts visible root `700000`, visible sibling `300000`, and four groups. `src/test/java/com/moovpark/moovparkbackend/services/executive/RevenueNetReportingIT.java:43` asserts zero branch and single-element result. | PASS in PostgreSQL. Root and branch predicate faults are killed independently. |
| 4 | Churn remains independent; custody and settlement filters remain unchanged. | `src/test/resources/revenue/net-revenue-assert.sql:17` asserts churn `1` while revenue includes the `-1`; line 18 asserts legacy custody `2450000`. `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:68` preserves reversal count predicate; line 300 preserves custody exclusion. `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:753` and line 783 still pass `REVERSAL_TYPES` to custody. Automated comparison of annotated query text against HEAD finds only `revenueTrend`, `aggregateGrossByBranch`, and `partnerBreakdownComplex` changed; all other 14 annotated queries remain identical. | PASS for preservation, not a claim that custody semantics solve broader C12. |
| 5 | Current zero/negative revenue gives no ratio. Prior zero/negative gives null prior while current remains. Payroll `250` / revenue `1000` gives `25%`. | `src/test/java/com/moovpark/moovparkbackend/services/executive/metrics/StaffCostRatioMetricProviderTest.java:31` asserts current `25`, prior `20`, and line 32 delta `25`; lines 35–36 assert no key for zero/negative current; lines 40–41 assert null prior and null negative-prior delta. `src/main/java/com/moovpark/moovparkbackend/services/executive/metrics/StaffCostRatioMetricProvider.java:42` rejects current `<=0`; line 44 accepts only prior `>0`. | PASS: all three focused tests run successfully. |
| 6 | Preserve query/API names and keys except the internal exclusion argument; no historical writes. | `src/main/java/com/moovpark/moovparkbackend/repositories/RevenueLedgerRepository.java:44`, line 279, and line 431 retain names. `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:827` calls the new three-argument internal method. `src/main/java/com/moovpark/moovparkbackend/dto/response/RevenueResponses.java:38` and line 61 retain `grossTotal` and `partnerBreakdown`; DTOs are unchanged by C12. The reviewed C12 production changes are SELECT queries, the internal caller argument, and ratio guards; no C12 migration or ledger writer change exists. Fixtures use transaction-local tables and rollback. | PASS by compilation, diff review, and isolated query execution. |

No spec-precision gap was found within the explicitly bounded phase. Test
changes preserve the existing `ExecutiveTrendRepositoryIT` reversal seed and
strengthen its expected monetary value to the agreed signed basis. No test was
deleted or skipped to obtain a green unit gate. New C12 tests comprise three
unit methods and two integration methods.

## Gates and limits

| Gate | Evidence | Observed outcome |
| --- | --- | --- |
| Full main and test source compilation using cached dependency classpath | `/tmp/moovpark-net-revenue/check-java.py`; `compile-main.log`, `compile-test.log` | Main/test compilation exited 0. Existing deprecation/unchecked warnings remain. This is javac compilation, not a Maven lifecycle build. |
| Nearest unit regressions, including prior credit/payment/transfer work, ledger writers, revenue provider, and ratio provider | `/tmp/moovpark-net-revenue/unit.log:69` through line 81 | 285 found, 285 successful, 0 failed, 0 skipped. Shared author-run log inspected independently. |
| Independent focused ratio baseline | `/tmp/moovpark-net-revenue/verifier/ratio-baseline/test.log` | 3 found, 3 successful, 0 failed. Actual current source compiled into a scratch classpath ahead of cached classes. |
| Actual annotated query baseline | `python3 /tmp/moovpark-net-revenue/verifier/sensor-sql.py`; `baseline.log`, `independent-outcomes.log`, `sql-results.json` in that directory | Baseline and independent outcomes passed with zero SQL errors. Seven actual query methods were covered across baseline and extra cases. Native SQL is used directly; JPQL entity/property names are mechanically mapped to columns, including summary, partner, zone, and custody statements. |
| Spring/JPA integration attempt | `/tmp/moovpark-net-revenue/integration.log:7523` through line 7528; root error at line 7124 | 30 found, 0 successful, 30 failed during application-context initialization. Embedded PostgreSQL fails with `java.net.SocketException: Operation not permitted`. These are unavailable integration results, not passes or known production assertion failures. |

The integration attempt contains existing `EnrollmentTransferIT` and
`TuitionCreditMigrationIT`, existing `ExecutiveTrendRepositoryIT`, and new
`RevenueNetReportingIT`. Offline PostgreSQL verifies arithmetic and query SQL
but does not verify Spring Data parameter binding, Hibernate JPQL translation,
projection conversion, the migrated production schema, or HTTP serialization.
Rerun those integration classes in an environment that permits database sockets.

## Discrimination sensor

The financial-path sensor contains 15 plausible, isolated faults. SQL faults
mutate extracted query input under `/tmp`; Java faults mutate source copies,
compile successfully, and run the unchanged focused tests with scratch classes
first on the classpath. Every fault is detected by a financial or scope
assertion, or by the prohibited zero-denominator calculation. No compilation
error is counted as a detected fault.

| Fault | Production source | Test signal | Outcome |
| --- | --- | --- | --- |
| Exclude registration reversals from matrix | `RevenueLedgerRepository.java:423` | Matrix expected `1949999` / prior `100000` | Killed |
| Exclude event reversals from trend | `RevenueLedgerRepository.java:36` | Trend expected `1949999` | Killed |
| Exclude enrollment refund from partner totals | `RevenueLedgerRepository.java:271` | Partner expected `1949999` and root total `2949999` | Killed |
| Remove matrix root predicate | `RevenueLedgerRepository.java:426` | Foreign-root branch 8 forbidden | Killed |
| Remove trend root predicate | `RevenueLedgerRepository.java:38` | Foreign-root trend adds an extra group | Killed |
| Remove matrix visible-branch predicate | `RevenueLedgerRepository.java:427` | Root/sibling rows forbidden for that scope | Killed |
| Remove trend visible-branch predicate | `RevenueLedgerRepository.java:39` | Extra root/sibling groups forbidden | Killed |
| Exclude only prior-period registration reversal | `RevenueLedgerRepository.java:424` | Prior expected `100000`, not `120000` | Killed |
| Lose the last day's inclusive endpoint | `RevenueLedgerRepository.java:40` | Boundary sale missing from trend total | Killed |
| Turn signed partner amounts into absolute amounts | `RevenueLedgerRepository.java:271` | Partner negative rows must reduce totals | Killed |
| Restore old current `==0` guard | `StaffCostRatioMetricProvider.java:42` | Negative current must have no key | Killed |
| Let zero current reach percentage division | `StaffCostRatioMetricProvider.java:42` | Zero-current test raises division by zero | Killed |
| Restore old prior `!=0` guard | `StaffCostRatioMetricProvider.java:44` | Negative prior must be null, not `-20` | Killed |
| Let zero prior reach percentage division | `StaffCostRatioMetricProvider.java:44` | Zero-prior test raises division by zero | Killed |
| Replace percentage factor 100 with 1 | `StaffCostRatioMetricProvider.java:52` | Current expected `25`, not `0.25` | Killed |

**Sensor result:** 15 injected, 15 killed, 0 survived. Machine-readable records:
`/tmp/moovpark-net-revenue/verifier/sql-results.json` and `ratio-results.json`.
Run scripts: `sensor-sql.py` and `sensor-ratio.py` in that directory.

Real-tree porcelain matched before/after each sensor. Scratch Java source and
class copies were discarded after the run; scripts, SQL inputs, and logs remain
as evidence. Source checksums are recorded in `source-sha256.json`.
No git index, commit, stash, deploy, or historical financial data was changed.
The verifier's only workspace write is this report.

## Boundary and traceability

NETREV-01 and NETREV-02 meet the bounded acceptance criteria with the integration
limit above. The parent agent owns the spec status update; the verifier does not
edit the spec. No new implementation fix is required by this review.

Cash receipt/custody definitions, external refunds, earned revenue per taught
session, and C11 currency snapshots remain outside this phase. Preserving
custody filters is a regression assertion, not completion of those separate
accounting requirements. Earlier C8/V103 validation is not reopened by this
report.

No surviving fault, failed bounded assertion, or spec-precision gap requires a
new lesson. The sandbox integration limitation remains explicit for follow-up.
