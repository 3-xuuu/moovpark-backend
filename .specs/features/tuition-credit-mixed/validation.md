# Mixed tuition credit validation

## Validation: PASS

**Result**: PASS, with integration runtime limits below.

Date: October 22, 2026. Verifier: independent sub-agent; author and verifier
are different agents. Source of truth: `spec.md` in this directory.

The confirmed AC11 SQL defect and missing rejection cases were fixed and
independently reverified in one fix cycle. No actionable implementation defect
remains in the reviewed slice. HTTP, persisted transaction rollback, and
concurrency assertions remain unexecuted because integration contexts cannot
open sockets. This verdict covers the spec's focused gates and reported runtime
limits success criteria; it does not certify release readiness.

## Reviewed surface

Diff: working tree against HEAD `1b901ea105e9b1c8e7138c84729cd892c8f10452`,
including untracked files. Reviewed C8 changes in:

- `src/main/java/com/moovpark/moovparkbackend/controllers/TuitionCreditPaymentController.java`
- `src/main/java/com/moovpark/moovparkbackend/services/TuitionCreditPaymentService.java`
- `src/main/java/com/moovpark/moovparkbackend/models/Invoice.java`
- `src/main/java/com/moovpark/moovparkbackend/repositories/InvoiceRepository.java`
- `src/main/java/com/moovpark/moovparkbackend/services/RegistrationService.java`
- `src/main/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImpl.java`
- `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java`
- `src/main/resources/db/migration/V101__mixed_tuition_credit_payments.sql`
- `TuitionCreditMixedPaymentTest`, C8 additions in `TuitionCreditRevenueTest`,
  `impl/RegistrationServiceImplConfirmInvoiceTest`, `security/EnrollmentTransferIT`,
  and `security/TuitionCreditMigrationIT`, plus `tuition-credit/v101-*.sql`.

Existing Q13 changes are outside this verdict. No production or test files were
edited by this verifier. No commits were attempted; `.git` is read-only.

## Acceptance evidence

Paths below are relative to the backend root. Each citation identifies the
assertion matching the stated outcome; unexecuted assertions are labeled.

| AC | Spec outcome and exact assertion evidence | Result |
| --- | --- | --- |
| 1 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:64`: invoice ID 70 and status PAID; `:65`: credit 30 and collected 70.01; `:67`: charge PAID; `:68`: invoice amount 100.01; `:71`: saved application -30. `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java:472` asserts real invoice amount equals charge total. | PASS, unit |
| 2 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:116` rejects parent with `ForbiddenException`; `:117` verifies no account, credit, registration, or bank interactions. `:121` rejects foreign charge scope; `:125` rejects denied finance permission even on replay; `:126` verifies no financial writes. `src/test/java/com/moovpark/moovparkbackend/security/EnrollmentTransferIT.java:151`–`:153` specify HTTP 403 for parent, academic staff, and foreign owner. Foreign student scope is enforced by service `requireStudent` before debit; its route assertion is authored but unexecuted. | PASS for unit cases; route/student-scope runtime limit |
| 3 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:128` enumerates zero, negative, wrong sum, excess USD precision, and overflow values; `:130` asserts rejection; `:131` asserts no financial interactions. `:135` rejects fractional VND; `:136` asserts no interactions. | PASS, unit |
| 4 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:153` rejects EUR-only credit for a USD charge; `:154` verifies no saved application and no registration confirmation. Existing allocation logic remains shared with full-credit spending. | PASS, unit |
| 5 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:83` asserts trimmed reference and actual bank custodian 4; `:84`–`:86` assert account ID, number, and BANK_TRANSFER method. `:139`–`:142` reject absent/negative/inactive index, blank reference, and 201-character reference without debit or confirmation. | PASS, unit |
| 6 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditRevenueTest.java:58` asserts custodians `[1,3,2]`; `:60` asserts amounts `[10,20,70.01]`; `:62` asserts total 100.01. `:68` and `:71` reject missing funding/collector; `:72` verifies no revenue writes. | PASS, unit |
| 7 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:90` replays normalized decimal values; `:91` asserts original invoice 70 and credit 30; `:92` verifies one debit and one confirmation. `:98`–`:99` prove replay survives bank deactivation and does not relist the account. | PASS, unit |
| 8 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:103`–`:105` assert changed replay throws `BusinessException` with exact error code `TUITION_MIXED_PAYMENT_MISMATCH`; `:106` verifies only one debit. `:111` distinguishes absent reference from literal `null`. | PASS, unit |
| 9 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:158` asserts failed confirmation throws; `:159` asserts DUE and no invoice; `:160` verifies charge was not saved. `src/test/java/com/moovpark/moovparkbackend/security/EnrollmentTransferIT.java:183`–`:185` assert persisted credit applications and invoices are empty and charge remains DUE. Transaction annotation and runtime exception support rollback structurally; unit mocks cannot prove persisted rollback. | Unit PASS; persisted rollback unexecuted |
| 10 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditMixedPaymentTest.java:77`–`:79` verify charge lock, account lock, ledger read, debit, flush, then confirmation. `:147`–`:148` reject reused bank reference without writes. `src/test/resources/tuition-credit/v101-assert.sql:155`–`:159` expect SQLSTATE 23505 for duplicate same-custodian bank reference. `src/test/java/com/moovpark/moovparkbackend/security/EnrollmentTransferIT.java:199` expects concurrent statuses 200/400; `:204` expects total debit -300000; `:206` expects one PAID charge. | Lock order and unique reference PASS; concurrency unexecuted |
| 11 | `src/test/resources/tuition-credit/v101-assert.sql:22`–`:28` assert conserved split and unchanged legacy receipt. `:32`–`:46` reject mutation, deletion, and extra INSERT application. `:47`–`:51` reject moving an unrelated application into a settled charge. `:53`–`:85` reject wrong total, receipt-registration linkage, charge-registration student linkage, and seller linkage. `:88`–`:133` reject wrong credit sum, missing applications, missing final PAID linkage, wrong student, foreign collector, and currency mismatch. `:136`–`:145` reject all-credit mixed split and missing bank snapshot. Independent probe also drains deferred INSERT checks before attempting UPDATE and confirms credit remains 30. | PASS, SQL; original defect fixed |
| 12 | `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java:502`–`:505` assert plain cancellation of confirmed mixed invoice throws, retains CONFIRMED state, and does not revoke passes. Existing enrollment-exit path using `cancelConfirmedKeepingRevenue` remains available for proper withdrawal settlement. | PASS, unit |
| 13 | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditPaymentServiceTest.java:42`–`:50` exercise unchanged request-free full-credit service, debit -100.01, and guardian path without finance checks. `:54`–`:55` assert replay does not debit. `src/test/resources/tuition-credit/v101-assert.sql:26`–`:28` assert old receipt retains null mixed amount and TUITION_CREDIT method. | PASS, unit and SQL |

No spec-precision gap was identified. The spec intentionally specifies exact
error code only for replay mismatch. Rejection assertions elsewhere therefore
need not invent additional status codes or error contracts.

## Resolved findings

1. **AC11 UPDATE bypass, fixed.** Original V101 guard checked only the OLD charge
   and whether the OLD row was a referenced issuance. Its deferred checker ran
   only after INSERT. Independent PostgreSQL probe moved a -1 application from
   charge 7 to settled charge 1 after draining INSERT checks. Constraints
   accepted credit applications totaling 31 against a credit snapshot of 30.
   Corrected `src/main/resources/db/migration/V101__mixed_tuition_credit_payments.sql:87`
   now rejects UPDATE into a mixed receipt's charge before checking OLD
   membership. The original exploit now rejects and leaves credit total 30.
2. **AC11 missing rejection assertions, fixed.** New fixture cases at
   `src/test/resources/tuition-credit/v101-assert.sql:53` through `:85` explicitly
   reject wrong receipt total and registration/student/partner linkage.

Initial reproduction: `/tmp/moovpark-audit-c8-mixed/verifier-sql-probe.sql` and
`verifier-sql-probe.log`. Corrected independent rerun:
`/tmp/moovpark-audit-c8-mixed/verifier-sql-fixed.sql` and
`verifier-sql-fixed.log`. The corrected run reports PostgreSQL exit 0, no SQL
errors, and `FIXED: application UPDATE rejected and settled credit remains 30`.

## Build gates and runtime limits

- Author-provided compiled main/test outputs and logs were inspected. Focused
  gate in `/tmp/moovpark-audit-c8-mixed/unit.log`: 213 started, 213 successful,
  zero failed, zero skipped. This includes broader regression and Q13 coverage;
  the count is not a count of new C8 tests.
- Independent verifier baseline used existing compiled dependencies and
  `AuditTests` with `TuitionCreditMixedPaymentTest`, `TuitionCreditRevenueTest`,
  `RegistrationServiceImplConfirmInvoiceTest`, and
  `TuitionCreditPaymentServiceTest`: 58 started, 58 successful, zero skipped.
  Evidence: `verifier-sensor/baseline.log` under the audit directory.
- Existing SQL log contains all 101 migration markers and the V101 fixture
  success marker. Independent probe reapplied V93/V94/V101 fixture and migrations
  in a fresh transaction/schema, ran all V101 assertions successfully, then
  reproduced the original UPDATE bypass. A second independent probe reapplied
  the corrected fixture and verified the UPDATE rejection and conserved total.
  No socket was used. The all-migration harness replaces concurrent index creation with ordinary index creation for
  PostgreSQL single-user execution; it is not a production Flyway run.
- `/tmp/moovpark-audit-c8-mixed/integration.log` reports 12 selected integration
  tests failed before assertions with `java.net.SocketException: Operation not
  permitted`; zero tests successful. This provides no HTTP authorization,
  persisted service rollback, Hibernate/Flyway compatibility, or concurrent
  spending proof. The spec explicitly permits attempted integration with these
  limits reported. Run these suites in a socket-enabled environment before
  claiming those guarantees or release readiness.
- No existing test was deleted or weakened in the scoped diff. Historical full
  repository test counts were not established; no test-count delta is claimed.

## Discrimination sensor

Payment risk requires expanded manual mutation coverage. Six independently
compiled Java mutants ran against isolated class output directories. The runner
put each mutant ahead of the real compiled main output and used the Mockito
javaagent. All 58 selected tests passed before mutation.

| Mutation | Production location | Result and discriminating assertion |
| --- | --- | --- |
| Debit whole charge instead of chosen credit | `src/main/java/com/moovpark/moovparkbackend/services/TuitionCreditPaymentService.java:69` | KILLED, 7 failures; 100.01 debit cannot be funded by the fixture's 30 credit. |
| Omit mixed finance authorization | Same file, `:46` | KILLED, 2 failures; permission rejection and repeated authorization assertions fail. |
| Accept mismatched replay hash | Same file, `:51` | KILLED, 2 failures; expected mismatch rejection and absent/literal-null distinction fail. |
| Attribute credit revenue to collector | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:114` | KILLED, 2 failures; exact original custodian arrays differ. |
| Recognize gross amount again as new money | Same file, `:116` | KILLED, 1 failure; expected new-money 70.01 differs from 100.01. |
| Allow plain mixed cancellation | `src/main/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImpl.java:759` | KILLED, 1 failure; expected cancellation rejection fails. |

Java result: **6 injected, 6 killed, 0 survived**. Each mutant compiled successfully;
failures were behavior/test failures, not compiler failures. Runner and detailed
logs live under `/tmp/moovpark-audit-c8-mixed/verifier-sensor.py` and
`/tmp/moovpark-audit-c8-mixed/verifier-sensor/`.

An additional SQL mutant removed only the new destination-charge UPDATE guard.
The expanded fixture killed it with `Invalid mixed tuition settlement accepted`.
The fixed control passed with zero SQL errors. Evidence:
`/tmp/moovpark-audit-c8-mixed/verifier-sql-update-mutant.{sql,log}` and
`verifier-sql-recheck.py`. PostgreSQL single-user exit status alone is insufficient;
the runner also checks emitted SQL errors. Total sensor result: **7/7 killed**.

`verifier-sensor/porcelain-before` and `porcelain-after` are byte-identical.
Sensor never changed production/test sources. All scratch writes were under
`/tmp`; this report is the only verifier-authored workspace file.

## Compatibility and completion

Nullable invoice additions, unchanged payment-method enum, and no data backfill
preserve legacy full-credit rows. Same charge/account locks and registration
row lock preserve the established lock order. Bank references have both a
service check and a database unique index; the latter closes concurrent check
races. Credit applications retain original source revenue and custodian, while
new money uses the actual receiving node.

No implementation fix task remains from this review. MIXED-03 is independently
verified after the SQL correction. MIXED-01 and MIXED-02 have passing unit
evidence with the integration qualifications above. No spec or traceability
file was edited by the verifier. A grounded lesson is recommended:
“Check both OLD and NEW membership when UPDATE can move rows into an immutable financial settlement.”
No lesson-store file was written because this verifier may write only this
report and `/tmp` scratch.
