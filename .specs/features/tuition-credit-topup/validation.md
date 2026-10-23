# Tuition credit top-up validation

## Validation: PASS (qualified)

**Date**: 2026-10-22

**Spec**: `.specs/features/tuition-credit-topup/spec.md`

**Verifier**: independent verifier sub-agent; production, tests, and spec read-only

**Diff range**: uncommitted feature surface over
`1b901ea105e9b1c8e7138c84729cd892c8f10452`; no feature commit exists.

No production correctness defect was found in this review. This verdict covers
the available compilation, unit, single-user SQL, and mutation gates. It does
**not** certify successful HTTP integration, transactional rollback through
Spring/Hibernate, or concurrent multi-session database execution. Those runs
cannot start in this environment because socket creation is denied. The spec's
success criteria explicitly require preserving that distinction.

## Scope and task completion

Reviewed the new `TuitionCreditTopUpService`, its two controller routes, V102,
nullable invoice/ledger links, repository locks and lookup methods, cancellation
protection, the three existing top-up writers' new card locks, and feature tests.
V101 and earlier class-cancellation work were inspected only where compatibility
with this feature requires it; they were not independently re-audited here.

| Execution step | Status | Evidence |
| --- | --- | --- |
| Service, controller, nullable links | Implemented; unit gate passes | Service and captured debit/receipt payloads below |
| SQL conservation and external-writer guards | Implemented; single-user PostgreSQL gate passes | V102 fixture and four SQL mutation kills |
| Integration, refund compatibility, independent verification | Tests implemented; runtime integration unavailable | Inspected assertions below; context fails before application execution |

## Acceptance assertion mapping

Paths in this table use these exact prefixes:

- `T`: `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditTopUpServiceTest.java`
- `I`: `src/test/java/com/moovpark/moovparkbackend/security/EnrollmentTransferIT.java`
- `S`: `src/test/resources/tuition-credit/v102-assert.sql`
- `O`: `src/test/java/com/moovpark/moovparkbackend/services/impl/MoovPassTopUpServiceImplTest.java`
- `D`: `src/test/java/com/moovpark/moovparkbackend/services/impl/MoovPassAuthorizationScopeTest.java`
- `R`: `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java`

All 12 acceptance criteria have located assertions with spec-matched outcomes.
The runtime qualifications are explicit; locating an integration assertion does
not mean that integration test executed successfully.

| AC | Spec-defined outcome | Located assertion expressions | Finding |
| --- | --- | --- | --- |
| 1 | Exactly 100.01 USD debit, 5 added sessions, PAID, one confirmed credit invoice | `T:63` `assertThat(result.amount()).isEqualByComparingTo("100.01")`; `T:65` `assertThat(key.getTotalSessions()).isEqualTo(15)` and `assertThat(key.getRemainingSessions()).isEqualTo(5)`; `T:67` `.containsExactly(new BigDecimal("-50.01"),new BigDecimal("-50"))`; `T:64` request status equals `PAID`; `T:82` payment method equals `TUITION_CREDIT`; `T:83` receipt status equals `CONFIRMED`; `T:80` captures the single saved receipt | Unit payload/state assertions pass. SQL `S:36` checks exact debit, quantity, lot price, receipt amount, and resulting balance. |
| 2 | Reject absent PAY, tenant/student/seller scope, or staff finance permission before writes, including replay | `T:110` `.isInstanceOf(ForbiddenException.class)` on guardian replay; `T:111` `verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue)`; `T:115` `.hasMessageContaining("foreign student")`; `T:120` `.isInstanceOf(ForbiddenException.class)` for foreign seller root; `T:127` `.hasMessageContaining("seller scope denied")`; `T:130` `.hasMessageContaining("finance denied")`; `T:132` successful authorized invoice equals 70. `I:243` staff replay HTTP status equals 403 and `I:247` authorized replay invoice equals original ID | Unit rejection branches pass. Actual staff HTTP/replay permission execution remains unavailable. Service checks all permissions before its PAID replay branch. |
| 3 | Reject invalid approval/price/card/enrollment/class without spending | `T:136` `.hasMessageContaining("approved top-up")` for every enum except APPROVED/PAID; `T:140`, `T:142`, `T:144` `.hasMessageContaining("approved sessions")` for zero sessions, zero amount, and fractional VND; `T:157` through `T:163` reject revoked/wrong-student/non-session/frozen/cancelling cases; `T:164` `verify(credits,never()).save(any())`; `T:176` rejects overflow | Representative invalid states and each major guard pass. Null/negative variants and separate class-closed/mismatched-seller variants are supported by inspected guards, not individually enumerated runtime cases. No exact rejection text/code is mandated by this AC. |
| 4 | Insufficient approved currency leaves financial/session state untouched | `T:168` `.hasMessageContaining("not enough tuition credit")`; `T:172` `verify(credits,never()).save(any())`, remaining sessions equal 0, and no invoice/lot/revenue interactions; `I:263` top-up credit rows `.isEmpty()` and `I:264` remaining sessions equal 8 | Unit gate passes. HTTP state assertions exist but did not execute. The allocation call receives approved currency and amount. |
| 5 | Keep original issuance funding and custodians; approved gross revenue and priced purchase lot | `T:69` custodians `.containsExactly(1,3)`; `T:70` revenue IDs `.containsExactly(80,81)`; `T:71` source credit IDs `.containsExactly(40,41)`; `T:77` `recordPurchase(key,5,"TOPUP_TUITION_CREDIT",10,99,new BigDecimal("100.01"),"USD")`; `T:78`/`T:79` revenue payloads are exactly 50.01/50.00 at custodians 1/3; `S:38` lot amount equals 100.01 | Captured debit values and exact lot/revenue argument assertions pass. Existing `SessionLedgerService.recordPurchase` constructs PURCHASE with amount/currency at source lines 80–84; existing revenue method constructs MOOVPASS_TOPUP at source lines 196–205. End-to-end revenue persistence remains part of unavailable integration. |
| 6 | Replay existing receipt, no repeat debit/sessions/lot/revenue, including revoked/moved card | `T:98` replay invoice equals 70 and sessions equal 5; `T:99` remaining sessions equal 5 and card lock called once; `T:100` two original allocation saves, one invoice, and one purchase total; `I:255` post-withdrawal replay HTTP equals 200; `I:256` allocation count remains 1 | Revoked-card unit replay passes. Moved/withdrawn-card path has source support and integration assertions; runtime remains unavailable. Replay returns before card lookup or revenue call. |
| 7 | Non-credit paid request rejects with TOPUP_ALREADY_PAID | `T:105` `assertThat(((BusinessException)e).getErrorCode()).isEqualTo("TOPUP_ALREADY_PAID")`; `T:106` no account/credit/card/lot/revenue interactions | Exact required error code passes. |
| 8 | Any external intent/proof blocks with TOPUP_EXTERNAL_PAYMENT_HISTORY; concurrent creation and credit cannot both commit | `T:150` error code equals `TOPUP_EXTERNAL_PAYMENT_HISTORY`; `T:153` manual proof branch rejects; `S:94`/`S:95` seed CANCELLED/REJECTED history; `S:96`/`S:97` `topup_expect_rejected(...)`; `S:98` through `S:101` reject new/reassigned intents and proofs for settled credit; `I:312` `assertThat(result.getResponse().getStatus()==200).isEqualTo(!inserted)` | Unit and sequential SQL assertions pass. Actual concurrency assertion did not execute. SQL locks shared request before checking receipt; service locks request before history query. |
| 9 | Entire settlement rolls back after any write failure | `T:181` lot failure propagates; `T:182` request remains APPROVED with null paidAt; `I:327` applications `.isEmpty()`; `I:328` receipt `.isEmpty()`; `I:329` request APPROVED; `I:330` card balance 8; `I:332` purchase lots `.isEmpty()`; `S:110` through `S:113` reject residual writes after failed subtransactions | SQL fixture subtransaction atomicity passes. Service's single `@Transactional` boundary is inspected. Spring/Hibernate rollback is **not empirically proven**; only the lot-write injection is present, not separate invoice/revenue/request fault injections. |
| 10 | SQL issuance cap, unique allocation, matched settlement, immutable OLD/NEW membership | `S:49` through `S:60` call `topup_expect_rejected(...)` on wrong funding/sessions/receipt/lot/currency/student/root/PAID/price; `S:63` through `S:76` reject mutation/deletion and NEW ledger/lot membership; `S:79`/`S:81` expect unique violation `23505`; `S:87` through `S:90` reject both charge and top-up overdraw | SQL gate passes. Helper `S:5` forces deferred checks and `S:6` raises `XX000` if invalid mutation succeeds; `S:7` accepts only expected rejection state. SQL mutants independently validate these assertions. |
| 11 | Preserve old flows; withdrawal values priced TOPUP_ lot/new funding; whole registration cancellation rejects credit-top-up funding | `S:43` through `S:45` reject changed old/full/mixed receipt values; `O:451` old manual remaining balance equals 12; `O:484` old online remaining balance equals 12; `R:514` `.isInstanceOf(BusinessException.class).hasMessageContaining("withdrawal")`; `R:516` registration stays CONFIRMED; `I:254` withdrawal credit balance equals 800000 | Old-writer and cancellation unit gates pass. Existing refund code accepts all `TOPUP_` refs and selects MOOVPASS_TOPUP funding at `RevenueLedgerServiceImpl.java:262`. Actual withdrawal integration did not execute. |
| 12 | Add to actual debt balance; all existing top-up writers lock before reading | `T:94` remaining sessions equal 3 and total equal 15 after adding 5 to -2; `T:87` card lock and pessimistic refresh precede allocation; `O:453`/`O:454` request then card lock; `O:486`/`O:487` same for online; `O:456`/`O:489` no unlocked key lookup; `D:83`/`D:84` direct writer total equals 15 and remaining equals 3; `D:86`/`D:90` lock and no unlocked read | Unit state/order checks pass. Cross-method concurrent lost-update execution is not available. |

For full-path evidence independent of the abbreviations:
`src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditTopUpServiceTest.java:63`
asserts `assertThat(result.amount()).isEqualByComparingTo("100.01")`;
`src/test/resources/tuition-credit/v102-assert.sql:69` rejects UPDATE into NEW
`TOPUP_TUITION_CREDIT` membership.

## Reverse mapping and test adequacy

| Assertion locations | Requirement anchor | Retain |
| --- | --- | --- |
| T:61–90, captured result/debits/receipt and exact lot/revenue payloads | AC1, AC5, AC12 | Yes |
| T:94, remaining 3/total 15 | AC12 | Yes |
| T:98–100, original receipt and no repeat settlement | AC6 | Yes |
| T:104–106, exact already-paid error | AC7 | Yes |
| T:110–132, PAY/student/root/seller/finance denial and success | AC2 | Yes |
| T:136–145, approval state and amount precision rejection | AC3 | Yes |
| T:149–154, intent/proof rejection | AC8 | Yes |
| T:157–164, card/enrollment/class rejection | AC3 | Yes |
| T:168–172, insufficient credit and root account mismatch | AC2, AC4 | Yes |
| T:176–177, balance overflow rejection | AC3, AC12 | Yes |
| T:181–183, lot failure propagation and unpaid request | AC9 | Yes |
| S:36–116, money/lot/receipt invariants and rejected mutations | AC1, AC3, AC5, AC8–11 | Yes |
| I:225–256, authorized/replayed/withdrawn HTTP settlement | AC1, AC2, AC5, AC6, AC11 | Yes; execution unavailable |
| I:262–272, insufficient balance and existing history | AC4, AC8 | Yes; execution unavailable |
| I:286–292, duplicate credit calls | AC6 | Yes; execution unavailable |
| I:311–314, credit/intent race exclusion | AC8 | Yes; execution unavailable |
| I:326–332, persisted rollback state | AC9 | Yes; execution unavailable |
| O:451–465, O:483–493, existing writer balances/evidence/locks | AC11, AC12 | Yes |
| D:83–90, direct writer balance and locks | AC12 | Yes |
| R:514–517, prevent plain registration cancellation | AC11 | Yes |

No assertions were modified, removed, skipped, or weakened. Captured application
and receipt assertions validate values, not merely save counts. Exact mock
argument equality verifies the service boundary for purchase price and revenue
funding; it does not substitute for persisted integration state. Those boundaries
are therefore qualified above. Existing JUnit/AssertJ/Mockito conventions and
test locations are preserved. No additional CONTRIBUTING.md was found.

## Gate evidence and reproducible commands

All commands run from `moovpark-backend`.

Author-produced artifacts were read independently:

- `/tmp/moovpark-audit-c8-topup/compile-main.log`: full main-source compilation
  succeeds; `/tmp/moovpark-audit-c8-topup/compile-test.log`: full test-source
  compilation succeeds, with existing deprecation/unchecked warnings.
- `/tmp/moovpark-audit-c8-topup/unit.log`: **259 found, 259 successful,
  0 failed, 0 skipped** across 23 JUnit containers. Earlier gate had 256 tests;
  three additional writer-lock tests bring this gate to 259.
- `/tmp/moovpark-audit-c8-topup/sql.log`: 102 migration files submitted,
  V101 and V102 fixture pass markers, no ERROR/FATAL/PANIC lines. Offline runner
  replaces concurrent index creation with normal index creation; this does not
  prove production concurrent-index rollout behavior.
- `/tmp/moovpark-audit-c8-topup/integration.log`: **18 found, 0 successful,
  18 context failures**, caused by `java.net.SocketException: Operation not
  permitted` during embedded PostgreSQL initialization. This is a failed runtime
  gate caused by environment limits, not 18 application assertion failures.

The verifier independently ran:

```bash
python3 /tmp/moovpark-audit-c8-topup/verifier-sensor.py
python3 /tmp/moovpark-audit-c8-topup/verifier-extra-direct.py
python3 /tmp/moovpark-audit-c8-topup/verifier-sql-sensor.py
python3 /home/dat-tran/.agents/skills/tlc-spec-driven/scripts/validate_state.py tuition-credit-topup
```

The Java runner reads `runtime-classpath`, `lombok`, and `mockito` from the same
scratch directory, compiles each copied production class using `javac -cp ...
-processorpath ... -d <scratch/classes> <copied-source>`, and places that directory
before baseline classes when launching `java -javaagent:<mockito> -cp ...
AuditTests`. Baseline is **70 successful, 0 failed, 0 skipped** for
`TuitionCreditTopUpServiceTest`, `MoovPassTopUpServiceImplTest`,
`MoovPassAuthorizationScopeTest`, and `RegistrationServiceImplConfirmInvoiceTest`.
The extra direct-debt run discovers three tests and kills its target with the
exact value assertion `expected: 3 but was: 5`.

The SQL runner initializes a fresh scratch cluster per case with
`/tmp/moovpark-audit-c8-mixed/postgres/bin/initdb -D <scratch/data> -A trust
--no-locale`, then invokes `postgres --single -j -D <scratch/data> postgres`
with `LD_LIBRARY_PATH=/tmp/moovpark-audit-c8-mixed/postgres/lib`. It applies
V93/V94/V101/V102 fixture schemas and assertions in one transaction. Its
independent baseline exits 0 with no SQL errors and the V102 pass marker.

## Financial discrimination sensor

**Depth**: 15 valid targeted mutations across service authorization, money,
session accounting, replay, existing writers, and SQL integrity. All Java
mutants compile. Each counted kill is an assertion failure, not a compiler error
or application-context initialization failure.

| Mutation | Production location | Assertion that kills it |
| --- | --- | --- |
| Omit staff finance check | `TuitionCreditTopUpService.java:51` | T:130, expected finance rejection |
| Omit seller/root check | `TuitionCreditTopUpService.java:54` | T:120, expected ForbiddenException |
| Ignore existing intent | `TuitionCreditTopUpService.java:67` | T:149, expected history rejection |
| Make application amount positive | `TuitionCreditTopUpService.java:91` | T:67, exact -50.01/-50 payload |
| Replace issuance custodian with seller | `TuitionCreditTopUpService.java:90` | T:69, exact custodians 1/3 |
| Record zero-priced lot | `TuitionCreditTopUpService.java:94` | T:77, exact 100.01 purchase argument |
| Assign revenue to seller custodian | `TuitionCreditTopUpService.java:96` | T:78, expected custodian 1, actual 2 |
| Reset credit-paid remaining balance | `TuitionCreditTopUpService.java:93` | T:94, expected 3, actual 5 |
| Return wrong invoice ID on settlement/replay | `TuitionCreditTopUpService.java:106` | T:61/T:98/T:132, expected 70, actual 0 |
| Restore unlocked online key lookup | `MoovPassTopUpServiceImpl.java:447` | O:483, expected successful application, actual false |
| Reset direct staff writer debt | `MoovPassKeyServiceImpl.java:498` | D:84, expected 3, actual 5 |
| Remove shared issuance budget limit | `V102__tuition_credit_session_topups.sql:39` | S:87–90 reject overdraw; helper raises `Invalid credit top-up accepted` |
| Remove append-only ledger guard | `V102__tuition_credit_session_topups.sql:47` | S:63, invalid UPDATE succeeds and helper fails |
| Remove NEW lot-membership guard | `V102__tuition_credit_session_topups.sql:156` | S:69, unrelated lot reassignment succeeds and helper fails |
| Remove external writer's settled-receipt rejection | `V102__tuition_credit_session_topups.sql:169` | S:98, external intent insert succeeds and helper fails |

**Result**: **15/15 valid mutations killed; 0 survived**. One additional attempted
direct-staff-lock mutation compiled but caused an unconfigured mock lookup to
throw `ResourceNotFoundException`; it is excluded from the assertion-kill count.
The direct-debt mutation replaces it. The initial runner's conservative exception
classifier also labels Mockito argument-equality failures invalid; the actual
logs show expected/actual payload mismatch. The extra runner records that
classification correction in `verifier-sensor/results.json`. Neither issue is a
surviving behavior fault or a production failure.

Before/after `git status --porcelain` snapshots match for both sensor runs.
Workspace production/tests/spec were never mutated. Mutated source/classes and
scratch database clusters are discarded after execution; scripts, result JSON,
and logs remain under `/tmp/moovpark-audit-c8-topup/` for audit evidence.

## Source inspection findings and remaining execution limits

- Service locks request, performs authorization (including replay), then locks
  account and card. Pessimistic refresh precedes balance/card eligibility reads.
- Debit rows preserve issuance revenue/custodian and original currency. A single
  transaction includes debit, key, purchase, revenue, invoice, and PAID request.
- V102 budget guard locks original issuance and sums applications across both
  charge and top-up types. Append-only rows prevent UPDATE bypass of INSERT
  budgets. Unique source allocation and receipt prevent duplicates.
- OLD membership prevents removing settled financial links; NEW membership is
  rejected for lots and validated by deferred receipt settlement checks. The
  SQL sensor specifically tests the NEW lot membership safeguard.
- Both external table triggers lock the same top-up request before checking
  credit receipts. Historical intent/proof status is deliberately irrelevant.
- Existing manual, online, and direct staff writers obtain pessimistic card
  locks before balance changes. Their exact unit balances/evidence remain valid.
- Withdrawal retains the existing `TOPUP_` lot/refund funding path. Whole
  registration cancellation now refuses confirmed credit-top-up funding.

No production fix is requested from this review. Before asserting full runtime
certification, rerun HTTP, withdrawal, rollback, same-request concurrency, and
credit/external-writer race cases in a socket-capable environment. Additional
invoice/revenue/request failure-injection cases and a cross-method simultaneous
card-write test would strengthen runtime evidence; they are not supplied by
the current lot-failure test or mocked lock-order checks.

The 12-criterion assertion map contains no spec-precision gap. Execution limits
remain recorded here rather than converted into successful runtime claims.
No surviving mutant or implementation deviation requires a learned-rule entry.

## Independent follow-up: point-funded top-up locking

**Date**: 2026-10-23

**Result**: PASS (qualified; runtime integration remains unavailable)

**Scope**: Spec section “Compatibility follow-up: point-funded top-up locking,”
preserving AC11/AC12. The earlier V102 report above remains historical evidence.
This follow-up reviews only `PointMoovPassPayService`, its five new focused
unit cases, and compatibility assertions in the existing point-payment IT.
No migration or unrelated C12 implementation was re-audited.

No correctness defect was found in the final change. The service now refreshes
its locked request, rechecks ownership after refresh, checks APPROVED, and locks
the card before wallet access. The card has no prior service read in this
transaction. Both request/card repository methods declare PESSIMISTIC_WRITE.
The wallet acquires its own pessimistic lock during redemption. Source order is
request, card, wallet; the change preserves quote behavior, pricing, order
construction, purchase lot, revenue call, and POINTS receipt construction.

### Follow-up assertion mapping

All test references below name
`src/test/java/com/moovpark/moovparkbackend/services/points/PointMoovPassTopUpLockTest.java`.
The service path is
`src/main/java/com/moovpark/moovparkbackend/services/points/PointMoovPassPayService.java`.

| Acceptance addition or preservation obligation | Exact assertion evidence | Outcome |
| --- | --- | --- |
| Observe another payment method's PAID state after waiting for request lock; reject before spending | `PointMoovPassTopUpLockTest.java:66` refresh callback sets PAID; `PointMoovPassTopUpLockTest.java:68` `assertThatThrownBy(() -> service.pay(owner,20)).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo("POINT_MP_TOPUP_NOT_PAYABLE")`; `PointMoovPassTopUpLockTest.java:70` `verifyNoInteractions(wallets,orders,items,invoices,sessions,revenue)` | Pass. Removing refresh produces actual assertion failures. This simulates refreshed state, not a running database race. |
| Recheck parent ownership after request refresh | `PointMoovPassTopUpLockTest.java:78` refresh callback changes parent ID to 11; `PointMoovPassTopUpLockTest.java:80` rejection `.isInstanceOf(ResourceNotFoundException.class)`; `PointMoovPassTopUpLockTest.java:81` no wallet/order/item/invoice/session/revenue interactions | Pass. Removing the post-refresh check is killed by the ownership assertion. |
| Eight approved sessions add to locked -2 debt as 6 remaining/18 total | `PointMoovPassTopUpLockTest.java:49` result sessions `.isEqualTo(8)`; `PointMoovPassTopUpLockTest.java:52` captured card remaining `.isEqualTo(6)` and total `.isEqualTo(18)` | Pass. Debt-reset and approved-quantity mutations fail exact state/value assertions. |
| Lock/refresh request, then lock card, then access/redeem wallet, then save card | `PointMoovPassTopUpLockTest.java:55` request lock then `refresh(request,LockModeType.PESSIMISTIC_WRITE)`; `PointMoovPassTopUpLockTest.java:56` card lock then `getOrCreate(1,PARENT,10)`; `PointMoovPassTopUpLockTest.java:57` `redeem(any())` then card save, plus `verify(keys,never()).findById(77)` | Pass. Both locked and unlocked lookups are stubbed at test lines 39–40, so restoring the unlocked read fails an explicit order assertion rather than a missing-mock exception. |
| Preserve eight paid points, paid balance 492, approved price, receipt, lot, and paid request | `PointMoovPassTopUpLockTest.java:50` points spent `.isEqualTo(8)` and paid balance `.isEqualTo(492)`; `PointMoovPassTopUpLockTest.java:53` request status PAID and paidAt non-null; `PointMoovPassTopUpLockTest.java:58` exact `recordPurchase(...,8,"TOPUP_POINTS",20,null,new BigDecimal("8000"),"VND")`; `PointMoovPassTopUpLockTest.java:60` receipt method POINTS; `PointMoovPassTopUpLockTest.java:61` amount `.isEqualByComparingTo("8000")`; test lines 62–63 assert `point-order-33` and custodian 1 | Pass for captured state and service-boundary payload. Persisted revenue/receipt behavior is not empirically established by mocks. |
| Insufficient wallet balance does not add sessions or receipt | `PointMoovPassTopUpLockTest.java:74` exact error code `POINT_INSUFFICIENT_BALANCE`; `PointMoovPassTopUpLockTest.java:75` `verify(keys,never()).save(any())` and `verifyNoInteractions(invoices,sessions,revenue)` | Pass for propagation and no downstream writes. Full transaction rollback of the earlier point-order insert remains runtime-unverified. |
| Keep read-only quote and pre-lock ownership rejection | `PointMoovPassTopUpLockTest.java:84` quote `.isEqualTo(8)`; test line 85 asserts no locked key lookup and no wallet/EntityManager interactions; `PointMoovPassTopUpLockTest.java:87` foreign parent gets ResourceNotFoundException; line 88 repeats absence of key/wallet/EntityManager access | Pass. Bypassing the initial ownership guard triggers the no-interactions assertion even though the later ownership check still rejects. |

Full-path citation:
`src/test/java/com/moovpark/moovparkbackend/services/points/PointMoovPassTopUpLockTest.java:52`
asserts `assertThat(saved.getValue().getRemainingSessions()).isEqualTo(6)` and
`assertThat(saved.getValue().getTotalSessions()).isEqualTo(18)`.

### Necessary-test mapping

| Focused test | Requirement anchor | Keep |
| --- | --- | --- |
| `PointMoovPassTopUpLockTest.java:47` locked balance, exact receipt, and lock order | AC11/AC12; approved-session/debt and pricing preservation additions | Yes |
| `PointMoovPassTopUpLockTest.java:65` other method paid while waiting | Refreshed PAID-state rejection addition | Yes |
| `PointMoovPassTopUpLockTest.java:72` insufficient wallet | Wallet-failure preservation addition | Yes |
| `PointMoovPassTopUpLockTest.java:77` owner changed while waiting | Ownership recheck addition | Yes |
| `PointMoovPassTopUpLockTest.java:83` quote and initial ownership | Read-only quote/ownership preservation addition | Yes |

Assertions were not modified, removed, skipped, or weakened by this verifier.
The tests use existing JUnit, AssertJ, Mockito, and service-test conventions.
They validate captured card/receipt values as well as required lock order.
All five tests map to the bounded follow-up. No spec-precision gap was found.

### Follow-up gates

Author-generated evidence, independently inspected:

- `/tmp/moovpark-topup-point-lock/compile-main.log` and `compile-test.log`:
  all main/test Java compiled successfully for the first four-test version.
  The final ownership guard and fifth test were subsequently compiled into
  the same cache. The sensor also independently compiles the final service.
- `/tmp/moovpark-topup-point-lock/unit-final.log`: **302 found, 302 successful,
  0 failed, 0 skipped**, across 24 selected regression test classes and
  28 JUnit containers. Prior point-lock baseline was 301; the post-refresh
  ownership case adds one test. This is a selected regression suite, not a
  claim that every repository unit test ran.
- `/tmp/moovpark-topup-point-lock/integration.log`: **36 found, 0 successful,
  36 application-context failures**, including all three existing
  `PointMoovPassFlowIT` cases. Embedded PostgreSQL startup fails with
  `java.net.SocketException: Operation not permitted`, before application
  assertions. This attempt predates the final ownership hardening and does
  not certify that final version's runtime behavior.

Verifier command:

```bash
python3 /tmp/moovpark-topup-point-lock/verifier.py
```

Exit 0. The independent focused baseline discovers **5 tests, 5 successful,
0 failed, 0 skipped**. The script compiles copied production mutants with
`javac -cp <cached-main/test/runtime> -processorpath <lombok> -d <scratch>
<copied-service>`. It prepends each mutant directory when running JUnit through
`AssertSensorTests` with Mockito's Java agent. The launcher explicitly reports
whether each failure is an `AssertionError`; compiler/startup exceptions do not
count as kills.

### Follow-up financial discrimination sensor

| Mutation | Final production location | Exact killing evidence |
| --- | --- | --- |
| Remove locked-request refresh | `PointMoovPassPayService.java:91` | Three assertion failures: refreshed-owner rejection, refreshed-PAID rejection, and refresh/lock order |
| Restore unlocked key lookup | `PointMoovPassPayService.java:103` | One VerificationInOrderFailure at focused test line 56; both lookup variants return the same configured card |
| Remove post-refresh ownership recheck | `PointMoovPassPayService.java:92` | One AssertionError at test line 80: expected ResourceNotFoundException is absent |
| Reset remaining debt to approved sessions | `PointMoovPassPayService.java:148` | One state assertion failure at test line 52: expected 6, actual 8 |
| Add one to approved session quantity | `PointMoovPassPayService.java:105` | One value assertion failure at test line 49: expected 8, actual 9 |
| Bypass initial ownership guard | `PointMoovPassPayService.java:187` | One NoInteractionsWanted assertion: request refresh occurred after pre-lock ownership should have rejected |
| Set POINTS receipt amount to zero | `PointMoovPassPayService.java:160` | One captured-value assertion failure at test line 61: expected 8000, actual 0 |
| Change POINTS receipt to CASH | `PointMoovPassPayService.java:165` | One captured-value assertion failure at test line 60: expected POINTS, actual CASH |
| Charge one extra point | `PointMoovPassPayService.java:209` | Two exact-value assertion failures: payment and quote expect 8, actual 9 |

**Result**: **9/9 valid mutants compile and are killed by assertions; 0 survive**.
The two essential refresh/key-lock mutants are valid assertion kills. Mutation
logs and JSON are under `/tmp/moovpark-topup-point-lock/verifier/`.

An earlier preliminary run overlapped the author's ownership hardening, so its
source/hash isolation check correctly rejected the run. It is excluded from all
counts above. The final run used stable service/test contents and records
identical before/after SHA-256 hashes and `git status --porcelain` snapshots.
Mutated source/classes are discarded after testing; scripts and evidence logs
remain. This verifier writes only this appended report section in the workspace.

### Follow-up runtime limits and verdict

The existing HTTP compatibility test supplies additional, currently unexecuted,
persisted-state assertions:
`src/test/java/com/moovpark/moovparkbackend/security/PointMoovPassFlowIT.java:161`
asserts paid wallet balance 300; line 162 asserts bonus balance remains 50;
line 163 asserts card balance 14; line 164 asserts request PAID; lines 167–175
assert one sale, matching negative POINT_SPEND_OFFSET, and one POINTS receipt;
line 181 rejects replay with `POINT_MP_TOPUP_NOT_PAYABLE`.
These assertions locate preservation evidence but did not run successfully.

No production fix is requested. The final local change passes available gates.
Request refresh tests simulate concurrent changes; they do not execute real
JPA/database contention. HTTP, actual concurrent payment-method serialization,
and full financial rollback remain runtime-unverified until a socket-capable
environment runs the integration gates. No new schema claim is made by this
follow-up. No surviving mutation or implementation deviation requires a lesson.
