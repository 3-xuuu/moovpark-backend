# Tuition credit transfer validation

## Validation: PASS (qualified)

**Date**: 2026-10-23

**Spec**: `.specs/features/tuition-credit-transfer/spec.md`

**Verifier**: independent verifier sub-agent; author and verifier are different agents

**Diff range**: uncommitted feature surface over `1b901ea105e9b1c8e7138c84729cd892c8f10452`; no feature commit exists.

The available compilation, unit, single-user PostgreSQL, and discrimination gates pass. No production correctness defect remains identified in this review. Two test discrimination gaps were found, corrected by the author, and independently reverified. Exact machine-code assertions were also strengthened.

This is not proof of successful HTTP execution, Spring/Hibernate transaction rollback, concurrent database execution, or withdrawal after a credit-funded transfer. All 24 attempted integration cases failed during application-context initialization because socket creation is denied. The spec explicitly permits a qualified result when these runtime claims remain unproven.

## Scope and execution steps

Reviewed `EnrollmentTransferService`, the applied-transfer ledger model/repository link, `RevenueLedgerService` and implementation, V103, service/revenue unit tests, the new transfer integration cases, and the V103 fixtures. V101 mixed-payment and V102 top-up work was considered only where this slice changes shared funding, lock, replay, or SQL behavior.

| Execution step | Result |
| --- | --- |
| Service, debit link, receipt, revenue funding API | Implemented; Java compilation and focused unit gates pass |
| Additive V103 and conservation/immutability fixtures | Implemented; fresh single-user PostgreSQL gates pass |
| Integration and independent verification | Test assertions implemented; 20 final faults killed; runtime integration unavailable |

## Spec-anchored assertion mapping

All eight criteria have evidence below. Executed unit/SQL assertions match the stated values. AC2, AC6, and AC8 also include runtime claims that remain qualified. No unresolved spec-precision gap was found.

| AC | Spec-defined outcome | Evidence and assertion | Result |
| --- | --- | --- | --- |
| 1 | Eight sessions move from 800000 to 1600000 VND; exactly 800000 credit is spent; one confirmed credit receipt collects no new money | `src/test/java/com/moovpark/moovparkbackend/services/EnrollmentTransferServiceTest.java:100`: difference `800000`, moved sessions `8`; debit amounts `containsExactly(-600000,-200000)` at line 103; invoice method `TUITION_CREDIT`, status `CONFIRMED`, amount `800000`, transfer `90`, null cash custodian/bank/reference at line 115; `verifyNoInteractions(banks)` at line 126 | Unit assertions pass; SQL VND settlement also passes |
| 2 | Permission, scope, balance, currency, stale quote, and card/enrollment/destination failures cannot commit financial or enrollment changes | `EnrollmentTransferServiceTest.java:134`: insufficient balance/foreign account reject; never save invoice/debit or call revenue/enrollment; line 157 asserts current finance denial; line 185 rejects stale quote, debt, frozen enrollment, closed destination and verifies no financial writes; line 199 rejects foreign student/source branch; line 229 rejects currency/unpriced history. `src/test/java/com/moovpark/moovparkbackend/security/EnrollmentTransferIT.java:157` asserts HTTP `400`, `TUITION_CREDIT_INSUFFICIENT`, unchanged source card, no credit or transfer row | Unit rejection assertions pass; committed state through HTTP is unproven |
| 3 | FIFO debit retains issuance, source, custodian, student/root/currency and target; destination receives carried 800000 plus applied 800000 under actual custodians; eight sessions retain 1600000 VND value and signed terms | `EnrollmentTransferServiceTest.java:103`: exact FIFO amounts and issuance IDs `501,502`, source IDs `601,602`, custodians `2,3`; line 108 asserts applied transfer `90`, null issuance transfer, student `5`, root `1`, VND, entry type and actor; line 124 asserts funding portions `600000` and `200000`; line 131 asserts `signed-v1` and destination lot call `1600000`. `src/test/java/com/moovpark/moovparkbackend/services/SessionLotRefundTest.java:130`: incoming custodians `1,2,4`, amounts `800000,600000,200000`, destination zone and transfer reference. `src/test/resources/tuition-credit/v103-assert.sql:35` asserts exact receipt, debit, lot money and quantity | Unit and SQL assertions pass |
| 4 | Replay returns original settlement, performs no new spend/move, checks current finance permission, and rejects credit/manual switching with exact code | `EnrollmentTransferServiceTest.java:150`: original transfer `90`; lines 152 and 155 assert exact `TRANSFER_PAYMENT_MISMATCH` in both directions; line 157 asserts `Finance denied`; line 158 asserts no debit/revenue/session/enrollment effects. `EnrollmentTransferIT.java:145` asserts same invoice; line 149 asserts mismatch code | Unit assertions pass; HTTP replay unproven |
| 5 | Either bank-evidence field rejects with `TRANSFER_CREDIT_EVIDENCE_INVALID`; zero/negative difference rejects with `TRANSFER_CREDIT_NOT_REQUIRED`; no debit | `EnrollmentTransferServiceTest.java:163` asserts exact evidence code for both fields; lines 165–170 cover index-only and reference-only; lines 171–176 assert exact nonpositive code for zero and negative differences; line 177 verifies no debit/invoice/revenue writes | Unit assertions pass; partial-evidence mutant now killed |
| 6 | Account lock precedes ordered classes, cards and enrollment; locked card refresh precedes fresh quote; failed writes roll back entire transaction | `EnrollmentTransferServiceTest.java:127`: `inOrder` verifies account, class `10`, class `20`, then cards; line 130 verifies pessimistic card refresh. `EnrollmentTransferService.java:101` locks account; lines 105–118 order class/card/enrollment locks and quote after refresh. `EnrollmentTransferServiceTest.java:179` asserts revenue failure propagates before session/enrollment moves. `EnrollmentTransferIT.java:184` injects a lot-write failure and asserts original balance `400000`, no transfer, unchanged card/enrollment and no destination lot. Lines 170 and 199 assert one settlement and credit-vs-top-up exclusion | Unit lock/refresh/failure-order assertions pass; actual rollback and concurrency unproven |
| 7 | Database enforces exact debit/receipt/lot totals, shared source budget, matching identity/funding, immutable settled evidence and OLD/NEW membership, preserving append-only credit | `src/test/resources/tuition-credit/v103-assert.sql:48`: rejects wrong debit, lot count, receipt, lot value/currency, student/root and receipt link; lines 57–58 reject balanced wrong source revenue and custodian; lines 61–83 reject mutation/deletion/reassignment of transfer, receipt, lots and debit, duplicate source and extra funding; lines 85–92 reject source overdraw shared with charge/top-up; lines 98–105 assert whole-VND settlement. `src/main/resources/db/migration/V103__tuition_credit_transfer_payments.sql:28` retains source identity and shared budget; lines 111–170 guard OLD and NEW membership | Single-user SQL passes; seven SQL faults killed |
| 8 | Manual/cheaper/cancellation/full-credit/mixed/top-up paths remain; withdrawal sees both carried/applied revenue and replay never restores sessions | `EnrollmentTransferServiceTest.java:71` preserves cash amount/custodian and signed terms; line 206 asserts cheaper-transfer credit `400000` without receipt/finance; line 244 preserves cancellation value `800000`, zero difference and eight sessions. `SessionLotRefundTest.java:145` and line 160 cover old manual/cheaper revenue behavior. `v103-assert.sql:42` retains V101/V102 receipt values, and line 132 retains cheaper-transfer issuance `50`. Existing mixed/full-credit/top-up tests pass in the 268-unit regression set. `EnrollmentTransferIT.java:150` withdraws destination `800000`, replays credit settlement, asserts one debit and revoked card | Unit/SQL compatibility passes; withdrawal/replay through persistent application flow unproven |

Test filenames without a full directory in this table refer to the fully qualified paths established in the same row or earlier rows.

## Discrimination sensor

Critical financial-path depth: **20 distinct final faults, 20 killed, zero unresolved survivors**. All Java mutants compiled and failed assertion-bearing tests; none are counted as compiler failures. SQL kills require the fixture's explicit `Invalid credit transfer accepted` failure. A PostgreSQL process exit alone is not treated as a SQL verdict.

| Fault | Production location | Final result |
| --- | --- | --- |
| Store positive rather than negative application amount | `EnrollmentTransferService.java:144` | Killed |
| Attribute debit custody to tenant root | `EnrollmentTransferService.java:143` | Killed |
| Omit current financial permission | `EnrollmentTransferService.java:96` | Killed |
| Accept credit/manual replay switch | `EnrollmentTransferService.java:283` | Killed |
| Omit bank-evidence rejection | `EnrollmentTransferService.java:94` | Killed |
| Accept zero difference | `EnrollmentTransferService.java:125` | Killed |
| Omit locked-card refresh | `EnrollmentTransferService.java:113` | Killed |
| Attribute applied-credit revenue to destination collector | `RevenueLedgerServiceImpl.java:360` | Killed |
| Accept underfunded revenue allocation | `RevenueLedgerServiceImpl.java:325` | Killed |
| Return wrong replay machine code | `EnrollmentTransferService.java:284` | Killed |
| Return wrong bank-evidence machine code | `EnrollmentTransferService.java:95` | Killed |
| Return wrong nonpositive-difference machine code | `EnrollmentTransferService.java:126` | Killed |
| Reject evidence only when both fields are present (`OR` to `AND`) | `EnrollmentTransferService.java:94` | Killed after test repair |
| Remove shared issuance cap | `V103__tuition_credit_transfer_payments.sql:40` | Killed |
| Remove exact transfer debit total | `V103__tuition_credit_transfer_payments.sql:65` | Killed |
| Remove OLD lot membership guard | `V103__tuition_credit_transfer_payments.sql:158` | Killed |
| Remove NEW lot membership guard | `V103__tuition_credit_transfer_payments.sql:162` | Killed |
| Remove OLD receipt membership guard | `V103__tuition_credit_transfer_payments.sql:113` | Killed |
| Remove issuance source-revenue match | `V103__tuition_credit_transfer_payments.sql:35` | Killed after fixture repair |
| Remove issuance custodian match | `V103__tuition_credit_transfer_payments.sql:36` | Killed after fixture repair |

Two initial survivors were valid coverage failures: combining the source/custodian removal escaped the original post-V103 fixtures, and changing bank-evidence `OR` to `AND` escaped the original both-fields-only test. The author added balanced wrong-source/wrong-custodian cases and separate partial-evidence requests. Independent reruns killed each source/custodian removal separately and killed the evidence condition fault. Machine-code assertions were also added and tested with three wrong-code faults. No production change was required for these gaps.

Scratch isolation used copied source/classes and separate single-user PostgreSQL clusters under `/tmp`, never stash or real-tree mutations. Each sensor recorded identical before/after real-tree porcelain and production/input hashes. The verifier's only workspace write is this report. Scripts and logs remain audit evidence; executable mutant files, compiled classes and disposable database clusters are discarded after verification.

## Gates and reproducible evidence

| Gate | Command/evidence | Result |
| --- | --- | --- |
| Full main/test Java compilation | `python3 /tmp/moovpark-audit-c8-transfer/check-java.py`; `compile-main.log`, `compile-test.log`; cached dependency classpath, Lombok processor and `-parameters` | Both compile successfully; existing warnings only |
| Focused regression set | Same script: `AuditTests` runs 19 selected service test classes with Mockito Java agent; `unit.log` | 268 found, 268 passed, zero failed/skipped; baseline 259, delta +9 |
| Strengthened final transfer/revenue tests | Author `unit-exact-codes.log`; independent `verifier-evidence-sensor-v2/baseline.log`, with current test independently compiled into `verifier-final-test` | 28 passed, zero failed/skipped |
| Complete schema and chained fixtures | `python3 /tmp/moovpark-audit-c8-transfer/check-sql.py`; fresh cluster; `sql.log` | 103 migrations and V101/V102/V103 fixtures pass; zero SQL errors. Single-user harness removes `CONCURRENTLY` from index creation because no concurrent sessions exist |
| Java discrimination | `verifier-sensor.py`, `verifier-code-sensor.py`, `verifier-evidence-sensor-v2.py` under `/tmp/moovpark-audit-c8-transfer/` | 9 + 3 + 1 faults killed |
| SQL discrimination | `verifier-sql-sensor.py`, `verifier-sql-source-sensor-v2.py` in the same scratch directory | 5 + 2 faults killed; final baseline fixture passes with zero SQL errors |
| Attempted integration | `check-java.py`; `integration.log` | 24 found; zero successful; 24 application-context failures before execution; embedded PostgreSQL socket creation reports `Operation not permitted` |

The full 268-unit baseline and original fourteen mutation kills remain applicable to this slice: its subsequent edits only strengthened existing test assertions and added balanced SQL rejection inputs. The reviewed transfer production methods remained unchanged during those repairs. Later unrelated reporting edits in the shared revenue class are outside this validation's scope. The final changed test and latest V103 fixtures were independently recompiled/executed; no tests or assertions were removed or weakened.

## Quality and remaining limits

The additive nullable applied-transfer target preserves issuance links and historical rows. Debit/revenue payload assertions check values and custodians, not merely call counts. Lock ordering agrees with the top-up account-before-card path; the fresh quote follows card refresh. Shared allocation and existing settlement mechanisms are reused without a new payment endpoint or pricing policy. All nine added unit tests map to AC1–AC8; no unrelated tests were added in the reviewed slice.

`TRANSFERCREDIT-01`, `TRANSFERCREDIT-02`, and `TRANSFERCREDIT-03` have passing available evidence. Runtime authorization, atomic rollback at all application write points, cross-operation concurrency, and post-transfer withdrawal remain explicitly unverified until the integration suite can start with sockets permitted. There is no authorization to commit, deploy, or modify production data in this validation.

The author was asked to record project-local lessons from the resolved identity/evidence survivors. The verifier did not modify central lesson state because its authorized workspace write is limited to this report.
