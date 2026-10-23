# Validation: C12 phase 2 posted earned tuition — PASS

**Date:** 2026-10-23

**Spec:** `.specs/features/session-earned-revenue/spec.md`

**Verifier:** independent agent; author and verifier are separate.

**Diff range:** uncommitted earned-report changes against
`1b901ea105e9b1c8e7138c84729cd892c8f10452`.

**Result:** PASS for the bounded local gate defined in the execution plan.
Exact financial unit assertions, compilation, source review, and ten isolated
behavior faults passed verification. HTTP/JPA integration has not passed:
embedded PostgreSQL cannot open a socket in this sandbox. This report does not
certify production HTTP authorization, Hibernate query execution, scheduled-date
recognition, cash custody, or accounting policy.

## Scope and arithmetic

The reviewed implementation comprises `SessionLotAccounting`'s new earned
projection and orphan-correction counter, `SessionLedgerRepository`'s class
history query, the new report service and controller, and their two new test
classes. Existing C8 changes elsewhere in the dirty workspace are outside this
feature's diff surface.

Each student's history is replayed separately, using the existing FIFO units.
The report subtracts cumulative active charged value strictly before `from`
from cumulative active charged value strictly before `to + 1 day`. This gives
posting-period corrections and recognizes previously unpriced debt when later
funding supplies a price. It does not restate historical scheduled lesson dates.

Six charges from the first 10-session 1000000 VND lot cost 600000 VND, even with
a later 3000000 VND top-up. Reversing one original 100000 VND charge contributes
-100000 VND and -1 charged session. Three units from 100.00 USD contribute
33.33, 33.34, and 33.33 USD. Funding one owed unit with a two-session 600000 VND
purchase contributes 300000 VND with zero new charged sessions. Its report is
still incomplete because the opening unresolved count was one.

## Acceptance evidence

All eight criteria have source and assertion mappings. Paths are relative to
the backend root. `SessionEarnedRevenueServiceTest` assertions ran successfully;
`SessionEarnedRevenueIT` assertions are source evidence only because context
startup failed before their execution.

| AC | Spec-defined outcome | Assertion and implementation evidence | Verification |
| --- | --- | --- | --- |
| 1 | Exact 600000 VND and charged change 6; no averaging. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:50`: single VND amount `isEqualByComparingTo("600000")`; line 51: `chargedSessionChange().isEqualTo(6)`. Fixtures at lines 46–47 match both specified lot prices and six charges. `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:73` sums actual replayed unit values. | PASS: executed exact outcomes. |
| 2 | A reversal subtracts its original unit price and one charge; gifts add zero value and separate free count. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:59`: `isEqualByComparingTo("-100000")` after a later 300000 VND purchase; line 60: charged change `-1`. Lines 65–66 assert three charged sessions, two free sessions, and 50 USD from the one paid unit. `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:66` excludes inactive debits; line 72 counts free units separately. | PASS: executed; reversal and free-count faults killed. |
| 3 | Cumulative USD total 100.00, sorted separate currencies, no earned value from transfer/forfeit alone, exact destination consumption value. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:74`: `containsExactly(33.33,33.34,33.33)`; line 75: total `100.00`; lines 76–77: currency order `USD,VND` and VND `100000`. Lines 83–85 assert empty value/zero charges after transfer/forfeit, then `300` USD and one charge after consuming a destination unit. `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:41` uses a currency-keyed sorted map. | PASS: executed exact values and payload order. |
| 4 | Missing price/card and orphan reversal remain explicit uncertainty; later funding recognizes 300000 VND, zero new charge, closing unresolved zero. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:90`: empty amounts and unresolved closing `2`; line 91: two charges and incomplete. Lines 95–97 assert `300000`, charged change `0`, unresolved opening `1`, closing `0`, and incomplete. Lines 101–102 assert orphan isolation, closing `2`, and incomplete. `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:64` includes orphan corrections; line 69 checks missing card/unit/price. | PASS: executed; orphan and null-card faults killed. |
| 5 | Replay complete past history, include both dates, exclude next-day/future rows, retain historical state, partition students. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:53` verifies query cutoff `2026-10-01T00:00`; lines 106–110 place charges at the first instant and final microsecond, exclude next-day reversal, close the class, and assert `100` USD/two charges. Lines 99–102 assert two students' null-card rows cannot cancel each other. `src/main/java/com/moovpark/moovparkbackend/repositories/SessionLedgerRepository.java:15` selects all class rows before cutoff, ordered by student/time/id, with no enrollment/card-state join. `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:40` partitions students. `src/test/java/com/moovpark/moovparkbackend/security/SessionEarnedRevenueIT.java:43` revokes the pass and closes the class; lines 50–53 assert the historical result. | PASS for replay units and source preservation of historical rows. Repository binding and revoked-card HTTP assertions remain unproven. |
| 6 | Finance owner/accountant and seller scope allowed; other scope/personas and invalid dates rejected before ledger read. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:121` asserts scope rejection and `verify(ledger,never()).classHistoryBefore(...)`; line 123 repeats for reception; line 125 rejects parent; lines 128–133 allow accountant and reject reversed/null/MAX dates and missing seller. `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:31` checks tenant owner/accountant; line 35 requires seller scope before line 37 reads history. `src/main/java/com/moovpark/moovparkbackend/controllers/SessionEarnedRevenueController.java:14` declares the four finance roles and line 18 declares the exact path. `src/main/java/com/moovpark/moovparkbackend/security/Endpoints.java:498` includes this path; `src/main/java/com/moovpark/moovparkbackend/security/SecurityConfig.java:185` protects it before broad partner routes. `src/test/java/com/moovpark/moovparkbackend/security/SessionEarnedRevenueIT.java:63` enumerates foreign tenants/branches and all excluded roles; line 65 asserts 403, lines 66–67 allow authorized branch/root owners, line 54 allows accountant, and lines 78–79 assert invalid-date 400. | PASS for executed service access/date guards and route source review. Full HTTP role matrix remains unproven. |
| 7 | Exact metadata, amount/count/uncertainty fields; empty activity gives empty amounts, zeros, complete true; no row mutation. | `src/test/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueServiceTest.java:48` asserts class/date metadata; lines 49–52 assert basis and every response value; line 54 checks source lot amount and charge quantity unchanged. Lines 113–117 assert empty/unchanged prior activity has empty amounts and zero counts, with complete true. `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:26` is read-only; lines 37–54 only read/replay/project. `src/test/java/com/moovpark/moovparkbackend/security/SessionEarnedRevenueIT.java:46` through line 55 asserts serialized fields and unchanged ledger row count. | PASS for executed response values and source review; serialized HTTP/read-only JPA behavior remains unproven. |
| 8 | Preserve C2 valuation/transfer/refund and C8 behavior; no feature schema/data writes or averaging. | `src/test/java/com/moovpark/moovparkbackend/services/SessionLotAccountingTest.java:29` asserts remaining `3400000` and line 30 consumed `600000`; lines 52–57 preserve correction/FIFO position; lines 84–86 preserve exact rounding. `src/test/java/com/moovpark/moovparkbackend/services/SessionLotRefundTest.java:53` asserts original-lot refunds `-400000.00,-3000000.00`; lines 131–134 preserve funded transfer amounts. `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditRevenueTest.java:41` asserts receipt `100.01`. All selected regressions ran in the 297-test gate. The feature adds no migration or writer; the existing replay changes only increment a new uncertainty counter. | PASS for selected financial regressions, source scope, and no feature writes. |

No spec-precision gap or production correctness defect was found within this
explicitly bounded slice. The code matches the documented posting basis.
Historical moved/revoked/withdrawn rows survive because the query has no current
state filter; actual JPA execution remains subject to the integration limit.

## Discrimination sensor

The verifier compiled production source copies and the unchanged service tests
into an isolated `/tmp` class directory for every run. The scratch directory
preceded the cached application classes on the runtime classpath. Every mutant
compiled successfully and failed executed assertions. Compiler failures did not
count as kills. Each run included all 12 new service tests and all 12 existing
`SessionLotAccountingTest` cases.

| Fault | Location | Observed assertions failing | Outcome |
| --- | --- | --- | --- |
| Negate earned unit values. | `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:73` | 7 of 24 | Killed |
| Include already reversed charged debits. | `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:66` | 1 of 24 | Killed |
| Drop free-session count. | `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:72` | 1 of 24 | Killed |
| Hide orphan reversal uncertainty. | `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:64` | 1 of 24 | Killed |
| Treat missing-card charges as priced. | `src/main/java/com/moovpark/moovparkbackend/services/SessionLotAccounting.java:69` | 1 of 24 | Killed |
| Mix different students' histories. | `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:40` | 1 of 24 | Killed |
| Omit opening cumulative value subtraction. | `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:46` | 3 of 24 | Killed |
| Exclude a charge at the first instant of `from`. | `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:44` | 1 of 24 | Killed |
| Declare complete despite opening uncertainty. | `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:54` | 1 of 24 | Killed |
| Include future postings returned by the repository. | `src/main/java/com/moovpark/moovparkbackend/services/SessionEarnedRevenueService.java:39` | 2 of 24 | Killed |

**Sensor result:** 10 injected, 10 killed, zero survived. The unmodified scratch
baseline passed 24/24. Real-tree porcelain matched before/after; SHA-256 hashes
for all four copied production/repository/test source files also matched.
Mutated source and class directories were deleted. Logs, results, hashes, and
porcelain snapshots remain under
`/tmp/moovpark-session-earned/independent-sensor/`; the runner is
`/tmp/moovpark-session-earned/verify-sensor.py`.

## Gates and limits

| Gate | Evidence | Observed outcome |
| --- | --- | --- |
| Spec closure | `python3 /home/dat-tran/.agents/skills/tlc-spec-driven/scripts/validate_spec.py .specs/features/session-earned-revenue/spec.md` | Exit 0; zero errors/warnings. |
| Main/test compilation | `/tmp/moovpark-session-earned/check-java.py`, compile-main.log, compile-test.log | Both passed using `javac -parameters` and Lombok processing. |
| Selected full financial regression | `/tmp/moovpark-session-earned/unit.log` | 297 found/started/successful, zero failed/skipped/aborted; prior selection 285 plus 12 new unit cases. |
| Independent focused baseline | `/tmp/moovpark-session-earned/independent-sensor/baseline/test.log` | 24 passed, zero failed/skipped/aborted. |
| Independent fault runs | `/tmp/moovpark-session-earned/independent-sensor/results.json` | Ten compiled faults killed by assertion failures; isolation passed. |
| HTTP/JPA integration attempt | `/tmp/moovpark-session-earned/integration.log:2571` and line 7747 | 33 found, zero successful, 33 context-start failures, including three new earned-report cases. Root cause: `java.net.SocketException: Operation not permitted` while starting embedded PostgreSQL. No integration assertion executed. |

The failed integration startup is an environment limitation, not a passed test
or evidence that the endpoint works at runtime. Re-run all three
`SessionEarnedRevenueIT` methods with PostgreSQL/socket access before claiming
HTTP/JPA verification. No sandbox escalation, database write, commit, or deploy
was performed by this verifier.

## Quality and completion

The implementation reuses existing FIFO behavior and adds one narrow projection,
one SELECT query, and one scoped read-only endpoint. No extra abstraction or
unrelated change was needed. All 12 new unit cases and all three new integration
cases map to the eight criteria above. No existing test was removed or weakened
within this feature. Project instructions and the coding-guidelines,
tlc-spec-driven, and docs-writer skills informed this review.

The local implementation, independent sensor, and report deliverables are
complete. EARNED-01 is verified at the replay/service layer. EARNED-02 is verified
for response values, service guards, selected regressions, and route source;
HTTP/JPA assertions remain unverified. Spec/status changes belong to the
orchestrator, so this verifier changed only this validation file.

No new grounded failure, surviving fault, or spec deviation requires a lesson.
The existing sandbox integration limitation remains explicit above.
