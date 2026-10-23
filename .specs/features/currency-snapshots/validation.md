# Currency snapshots validation

## Validation: PASS for the offline acceptance scope

The implementation meets the six acceptance criteria under source review,
compiled service tests, and single-user PostgreSQL assertions. Runtime
integration remains unverified: 39 cases fail during application-context
creation because the sandbox denies sockets. This verdict does not establish
Flyway execution, Hibernate persistence, HTTP behavior, or concurrency safety.
It is not deployment approval.

**Date:** October 23, 2026.

**Spec:** `.specs/features/currency-snapshots/spec.md`.

**Diff surface:** Uncommitted C11 currency additions above HEAD
`1b901ea105e9b1c8e7138c84729cd892c8f10452`, including V104 and affected
receipt/revenue writers. Existing C8–C10/C12 changes share this dirty tree and
were excluded from the implementation verdict.

**Verifier:** Independent verifier sub-agent; implementation author differs
from verifier. Only this report was written in the real repository.

## Deliverable status

There is no `tasks.md`; the spec explicitly defines three ordered deliverables.

| Deliverable | Status | Evidence |
| --- | --- | --- |
| Nullable model fields, V104, regression fixtures | Complete | Model mappings and V104 reviewed; all SQL assertions pass. |
| Source and adjustment currency propagation | Complete | Receipt, ledger, adjustment, unknown-history, and canonical-casing assertions below pass. |
| Compile, affected units, offline migrations, runtime attempt, verification | Complete within workspace scope | Full Java compilation and focused units pass. Runtime cases were attempted and are blocked before assertions. |

## Acceptance evidence

Paths below are repository-relative. Each assertion targets the spec-defined
currency value or database outcome. Source review confirms that shared builders
connect the tested caller and ledger stages.

| AC / behavior | Expected outcome | Evidence and exact assertion | Outcome |
| --- | --- | --- | --- |
| AC1/6: charge receipt and unchanged source | Source `usd` creates receipt `USD`; amount remains 12.34; source remains `usd`. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java:221`: `assertThat(invoice.getCurrencyCode()).isEqualTo("USD")`; lines 222–223 assert unchanged `"usd"` source and `"12.34"` amount. | Pass |
| AC1: manual registration with charge | Locked due-charge `USD` is used. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java:196`: `verify(invoiceRepository).save(argThat(invoice -> "USD".equals(invoice.getCurrencyCode())))`. | Pass |
| AC1: registration payment intent | Intent `VND` reaches invoice. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplPaymentIntentTest.java:404`: `"VND".equals(inv.getCurrencyCode())` in saved-invoice matcher. | Pass |
| AC1: online/manual approved session top-up | Both receipts and revenue calls carry request `VND`. | `src/test/java/com/moovpark/moovparkbackend/services/impl/MoovPassTopUpServiceImplTest.java:464`: `assertThat(invoiceCaptor.getValue().getCurrencyCode()).isEqualTo("VND")`; same assertion at line 498. Lines 459 and 493 verify fifth revenue argument `eq("VND")`. | Pass |
| AC1/2: tuition-credit session top-up | Receipt `USD`; both funded portions use `USD`. | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditTopUpServiceTest.java:81`: `assertThat(receipt.getValue().getCurrencyCode()).isEqualTo("USD")`; lines 78–79 verify revenue amounts `50.01`/`50.00` and `eq("USD")`. | Pass |
| AC1/2: points-funded sessions | Receipt `VND`, with `VND` passed to revenue. | `src/test/java/com/moovpark/moovparkbackend/services/points/PointMoovPassTopUpLockTest.java:64`: `assertThat(invoice.getValue().getCurrencyCode()).isEqualTo("VND")`; line 65 verifies `recordMoovPassPaidWithPoints(..., eq("VND"))`. | Pass |
| AC1: paid direct staff top-up | Purchase lot, ledger call, and receipt share one chosen `USD`. | `src/test/java/com/moovpark/moovparkbackend/services/impl/MoovPassAuthorizationScopeTest.java:87`: `verify(sessionPurchasePricing).currencyOf(key)`; line 88 verifies `recordPurchase(..., "USD")`; lines 89–94 verify revenue argument and receipt `USD` despite a hypothetical second lookup returning `VND`. | Pass |
| AC1: cash and credit transfer receipts | Transfer currency `VND` reaches each receipt. | `src/test/java/com/moovpark/moovparkbackend/services/EnrollmentTransferServiceTest.java:77`: `assertThat(receipt.getValue().getCurrencyCode()).isEqualTo("VND")`; credit receipt assertion at line 116 is identical. | Pass |
| AC1: guest order | Order currency `VND` reaches receipt. | `src/test/java/com/moovpark/moovparkbackend/services/impl/GuestOrderServiceImplPaymentIntentTest.java:436`: `"VND".equals(invoice.getCurrencyCode())` in saved-receipt matcher. | Pass |
| AC1/6: point top-up snapshot | Top-up source `usd` wins over current program `VND`; receipt `USD`, source unchanged. | `src/test/java/com/moovpark/moovparkbackend/services/points/PointTopupCurrencyTest.java:46`: `assertThat(invoice.getValue().getCurrencyCode()).isEqualTo("USD")`; line 49 asserts `topup.getCurrencyCode()` equals `"usd"`. | Pass |
| AC2: ordinary receipt and explicit revenue | `USD` stays `USD` for a VN partner; NULL stays NULL. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencyTest.java:46`: `assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo(currency)` for NULL/USD/VND; lines 52, 57, and 74 assert USD on registration, explicit session top-up, and point top-up. | Pass |
| AC2: registration credit and new money | Every line uses receipt `USD`, retaining custody and sums. | `src/test/java/com/moovpark/moovparkbackend/services/TuitionCreditRevenueTest.java:59`: `assertThat(rows.getAllValues()).allSatisfy(r -> assertThat(r.getCurrencyCode()).isEqualTo("USD"))`; line 35 covers full credit, lines 60–64 check three custodians and total 100.01. | Pass |
| AC2/3: transfer incoming lines and unknown original | All incoming lines use transfer `VND`; outgoing unknown original remains NULL. | `src/test/java/com/moovpark/moovparkbackend/services/SessionLotRefundTest.java:160`: `extracting(RevenueLedger::getCurrencyCode).containsExactly(null,"VND","VND")`; lines 134–135 cover all credit-funded incoming lines and NULL outgoing line. | Pass |
| AC2: point redemption and spend offsets | Both lines use source `USD`. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencyTest.java:80`: `assertThat(saved(2)).extracting(RevenueLedger::getCurrencyCode).containsExactly("USD", "USD")`; same assertion at line 85 covers points-funded sessions and offset. | Pass |
| AC2: close-out caller and refund ledger | VN root with USD program passes USD and the exact refund amount. | `src/test/java/com/moovpark/moovparkbackend/services/points/PointCloseOutCurrencyTest.java:54`: `verify(revenue).recordPointRefund(eq(1), eq(99), eq(new BigDecimal("12.340")), anyString(), eq("USD"))`; `impl/RevenueCurrencyTest.java:91` asserts persisted USD and line 92 asserts -12.34. | Pass |
| AC3: reversal original including NULL | Original NULL/USD/VND copied; amount -12.34; no partner lookup. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencyTest.java:108`: `assertThat(row.getCurrencyCode()).isEqualTo(currency)`; lines 109–110 assert negative amount and `verifyNoInteractions(partners)`. | Pass |
| AC3: lot refunds and legacy conversion | VND/USD refunds copy original; legacy known USD and unknown NULL are preserved. | `src/test/java/com/moovpark/moovparkbackend/services/SessionLotRefundTest.java:58`: `assertThat(r.getCurrencyCode()).isEqualTo("VND")`; line 110 asserts USD. `LegacyTuitionCreditServiceTest.java:75` matches `r.getCurrencyCode()==null`; line 92 matches `"USD".equals(row.getCurrencyCode())`. | Pass |
| AC4: unknown receipt and legacy revenue methods | No charge or old method signatures yield NULL. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImplConfirmInvoiceTest.java:210`: `verify(invoiceRepository).save(argThat(invoice -> invoice.getCurrencyCode() == null))`; `impl/RevenueCurrencyTest.java:68` asserts `.isNull()`, line 98 asserts `containsExactly(null, null, null)`. | Pass |
| AC6: canonical casing independent of default locale | usd/uSd become USD; idr becomes IDR; NULL remains unknown. | `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueCurrencyTest.java:63`: `assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo(expected)` for the three exact CSV pairs at line 60; legacy NULL assertions at lines 68/98. Baseline rerun with `-Duser.language=tr -Duser.country=TR` passes. | Pass |
| AC4: existing rows | Pre-V104 invoice and revenue currency remain NULL, with amount 12.34 unchanged. | `src/test/resources/revenue/v104-assert.sql:13`: raises unless invoice `(currency_code IS NULL AND amount=12.34)` and revenue `(currency_code IS NULL AND gross_amount=12.34)` exist. | Pass, PostgreSQL |
| AC5: shape | NULL or three uppercase ASCII letters; lowercase, short, and numeric codes rejected on both tables. | `src/test/resources/revenue/v104-assert.sql:21`: `assert_currency_rejected` calls through line 26; USD/VND valid inserts at lines 19–20. `V104__transaction_currency_snapshots.sql:7` and line 9 use `COLLATE "C" ~ '^[A-Z]{3}$'`. | Pass, PostgreSQL |
| AC5: immutability | NULL-to-known, known-to-NULL, and known-to-other all fail on invoice and revenue. | `src/test/resources/revenue/v104-assert.sql:27`: six `assert_currency_rejected('UPDATE ...')` cases through line 32. | Pass, PostgreSQL |
| AC5: linked negative adjustment | Known mismatch and both NULL mismatches fail; matching USD and NULL succeed; repointing to mismatched original fails. | `src/test/resources/revenue/v104-assert.sql:33`: rejected inserts through line 35; matching inserts line 36; repoint rejection line 38; surviving row values checked at lines 43–44. | Pass, PostgreSQL |
| AC5: metadata updates | Existing currency stays unchanged while unrelated note updates and same-value currency updates succeed. | `src/test/resources/revenue/v104-assert.sql:39`: `UPDATE invoices SET note='exported'`; lines 40–45 require three updated rows and matching negative rows. | Pass, PostgreSQL |

All six ACs have concrete assertions. No spec-precision gap remains. Database
assertions are executed against PostgreSQL, not inferred from reading SQL.
The Spring migration wrapper at
`src/test/java/com/moovpark/moovparkbackend/security/TransactionCurrencyMigrationIT.java:13`
compiles, but its test body does not execute in this sandbox.

AC4 also has direct regression proof: `src/test/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImplTest.java:90`
and line 99 assert `verify(ledgerRepository, never()).save(any())` for free and
replayed transactions. Lines 78–83 assert seller scope, amount, zero
commission split, and custodian. The focused financial regression set retains
existing payment, authorization, custody, commission, debt, and retry assertions.

## Reverse mapping of tests

This map covers C11 additions and changed currency assertions. Other changes
already present in the dirty worktree belong to earlier work; their tests run
as AC4 regression guards.

| Test surface | Requirement claimed |
| --- | --- |
| `RevenueCurrencyTest.sellerRevenueKeepsReceiptCurrencyDespitePartnerCountry`, `registrationKeepsReceiptCurrency`, `explicitSessionTopupKeepsCurrency`, `pointTopupKeepsCurrency` | AC2; source-currency values, country conflict, and unknown evidence. |
| `RevenueCurrencyTest.sourceCodeCasingDoesNotBreakPreviouslyAcceptedCurrencies` | AC6; usd/uSd/idr exact outcomes. |
| `RevenueCurrencyTest.legacyTopupSignatureKeepsUnknownCurrency`, `legacyPointSignaturesKeepUnknownCurrency` | AC4; old signatures preserve NULL. |
| `RevenueCurrencyTest.pointSpendAndOffsetKeepSameCurrency`, `pointFundedSessionsAndOffsetKeepSameCurrency`, `pointRefundKeepsProgramCurrency` | AC2; both lines of point spending and explicit refund payload. |
| `RevenueCurrencyTest.reversalCopiesOriginalCurrencyEvenWhenCountryIsDifferent` | AC3; NULL/USD/VND originals, unchanged negative amount, no country lookup. |
| `PointTopupCurrencyTest.receiptUsesTopupSnapshotAfterProgramCurrencyChanges` | AC1/6; receipt uses canonical source and leaves source unchanged. |
| `PointCloseOutCurrencyTest.closeOutPassesProgramCurrencyWithTheRefundAmount` | AC2; actual close-out caller supplies currency and amount. |
| `RegistrationServiceImplConfirmInvoiceTest.confirmInvoice_settlesDueCharge_afterConfirming`, `chargePaymentCopiesChargeCurrencyToReceipt`, `confirmInvoice_noChargeForRegistration_doesNotTouchChargeSave` | AC1/4/6; locked charge, canonical source, and no-charge NULL. |
| Currency assertions on registration and guest payment-intent success tests | AC1; saved receipt payload. |
| Currency assertions on online/manual session-top-up success tests | AC1/2; saved receipt and explicit revenue-call payload. |
| `MoovPassAuthorizationScopeTest.paidStaffTopupUsesOneCurrencyForLotLedgerAndReceipt` | AC1; one source lookup reused for PURCHASE lot, receipt, and revenue. |
| Currency assertions on `TuitionCreditTopUpServiceTest` and `PointMoovPassTopUpLockTest` paid flows | AC1/2; credit/points receipt and funding currency. Remaining scope/amount/lock/error assertions guard AC4. |
| Currency assertions on cash and tuition-credit `EnrollmentTransferServiceTest` flows | AC1; receipt matches transfer. Remaining transfer behavior guards AC4. |
| `TuitionCreditRevenueTest` full-credit and mixed-receipt cases | AC2; every portion has USD; amount/custodian assertions guard AC4. Funding-error and replay tests guard AC4. |
| Currency assertions on `SessionLotRefundTest` refunds, credit transfer, and additional-money transfer | AC2/3; incoming currency and original-currency negative line, including NULL. Remaining conservation/cap/scope assertions guard AC4. |
| `LegacyTuitionCreditServiceTest.convertsExactHistoricalAmountAndKeepsCustodian`, `conversionCopiesKnownOriginalCurrency` | AC3/4; unknown and known original currency, exact amount. |
| V104 SQL fixture/assertions and `TransactionCurrencyMigrationIT` | AC4/5; old rows, shape, immutability, matching adjustments, and metadata updates. SQL assertions execute; runtime wrapper is blocked. |

No currency test is unclaimed. No existing test method was removed in the
reviewed files versus HEAD. No pre-C11 executable test-count baseline was
captured, so a precise C11-only count increase cannot be claimed in this dirty
tree. The verifier recorded a 370-case initial focused run, then 374 unique
focused cases after the caller and canonical-casing additions. None were
skipped, disabled, or weakened to make this feature pass.

## Discrimination sensor

Financial/data-integrity depth: expanded manual mutation testing. All faults
were injected into copied sources or SQL strings under
`/tmp/currency-independent`. Each Java mutant compiled successfully and loaded
before the independently compiled production classes. The Turkish-locale
baseline passed 101 tests with `-Duser.language=tr -Duser.country=TR` before
running Java mutants with the same flags.

| Mutation | Production location | Fault and detecting outcome | Status |
| --- | --- | --- | --- |
| M1-manual-charge | `src/main/java/com/moovpark/moovparkbackend/services/impl/RegistrationServiceImpl.java:848` | Replace the locked due-charge currency with NULL. Charge-receipt currency matcher fails. | Killed; test exit 1 |
| M2-currency-drop | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:970` | Drop currency in the shared positive ledger builder. Eleven currency assertions fail, including lowercase-source cases. | Killed; test exit 1 |
| M3-known-reversal | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:620` | Write NULL for a known original reversal. USD and VND assertions fail. | Killed; test exit 1 |
| M4-transfer-in | `src/main/java/com/moovpark/moovparkbackend/services/impl/RevenueLedgerServiceImpl.java:361` | Drop the carried transfer-in currency. Cash and credit transfer assertions fail. | Killed; test exit 1 |
| M5-legacy-unknown | `src/main/java/com/moovpark/moovparkbackend/services/LegacyTuitionCreditService.java:107` | Force legacy conversion negative lines to USD. Unknown-original matcher fails. | Killed; test exit 1 |
| M6-point-receipt | `src/main/java/com/moovpark/moovparkbackend/services/points/PointTopupService.java:529` | Use current point-program currency instead of the top-up snapshot. Expected USD, observed VND. | Killed; test exit 1 |
| M7-session-receipt | `src/main/java/com/moovpark/moovparkbackend/services/impl/MoovPassTopUpServiceImpl.java:476` | Drop currency from both online/manual session receipts. Both exact VND assertions fail. | Killed; test exit 1 |
| M8-locale-sensitive | `src/main/java/com/moovpark/moovparkbackend/utils/CurrencyResolver.java:24` | Replace Locale.ROOT with default-locale uppercase. Under Turkish locale, expected IDR, observed İDR. | Killed; test exit 1 |
| M9-unknown-fallback | `src/main/java/com/moovpark/moovparkbackend/utils/CurrencyResolver.java:24` | Replace unknown NULL with VND. Three unknown-history assertions fail. | Killed; test exit 1 |
| S1-shape | `src/main/resources/db/migration/V104__transaction_currency_snapshots.sql:7` | Permit lowercase ASCII. Fixture rejects the mutant because raw invoice `usd` is incorrectly accepted. | Killed; SQL assertion error |
| S2-immutable | `src/main/resources/db/migration/V104__transaction_currency_snapshots.sql:14` | Disable the immutability condition. NULL-to-USD update is incorrectly accepted. | Killed; SQL assertion error |
| S3-null-adjustment | `src/main/resources/db/migration/V104__transaction_currency_snapshots.sql:34` | Replace `IS DISTINCT FROM` with `<>`. NULL adjustment against USD original is incorrectly accepted. | Killed; SQL assertion error |

Twelve mutations were injected, twelve were killed, and zero survived. The
PostgreSQL process can return zero after an SQL error in single-user mode;
the sensor checked the explicit `Currency rule accepted invalid statement`
error rather than treating process status alone as proof.

The final sensor ran after source edits settled. Real-tree porcelain snapshots
`/tmp/currency-independent/sensor-status-before` and `sensor-status-after`
match byte-for-byte (`cmp` exit 0). Every source-byte check also passed.
Mutant source copies and class outputs were discarded after recording results;
logs remain in `/tmp/currency-independent/sensor` and the `S1`–`S3` log files.
The verifier did not change real code or tests.

## Independent gates

The spec calls for compilation, affected financial units, offline migrations,
and a runtime attempt. It explicitly limits what offline SQL proves. With no
`tasks.md`, these are the applicable gates.

| Gate | Executed command / artifact | Outcome |
| --- | --- | --- |
| All main Java | `python3 /tmp/currency-independent/check-java.py`; compiler uses `javac -encoding UTF-8 -parameters -processorpath <lombok> -d /tmp/currency-independent/main @/tmp/currency-independent/main-sources` | Exit 0; all main sources compiled independently. |
| All test Java | Same script; test compiler writes `/tmp/currency-independent/test` from `test-sources` | Exit 0; all tests compile, including the new migration wrapper. Existing warnings remain. |
| Focused financial units | Same script invokes `java -javaagent:<mockito> -cp <independent main:test:dependency classpath>:src/main/resources:src/test/resources AuditTests <29 service classes>` | 373 found, 373 passed, 0 failed, 0 skipped. See `unit.log`. |
| Added close-out caller | Same JUnit runner; `PointCloseOutCurrencyTest` also included in final Turkish-locale baseline | 1 additional unique test passed. Combined unique focused total: 374 passed, 0 failed, 0 skipped. |
| Non-default locale | Same runner with `-Duser.language=tr -Duser.country=TR` for seven affected service classes | 101 passed, 0 failed, 0 skipped. See `turkish-baseline.log`; overlaps the focused total. |
| All migrations and SQL fixtures | `python3 /tmp/currency-independent/check-sql.py` against fresh `initdb --encoding=UTF8 --locale=C --auth=trust` data directory | 104 migration files, zero SQL errors, V101–V104 fixtures/assertions passed. PostgreSQL exit 0. |
| Existing runtime integration set | Independent runner for EnrollmentTransferIT, TuitionCreditMigrationIT, RevenueNetReportingIT, ExecutiveTrendRepositoryIT, SessionEarnedRevenueIT, PointMoovPassFlowIT, and CustodyExternalRefundIT | 38 found, 0 successful, 38 failed before assertions during Spring context creation. See `integration.log`. |
| Currency migration runtime wrapper | Independent runner for `com.moovpark.moovparkbackend.security.TransactionCurrencyMigrationIT` | 1 found, 0 successful, 1 failed before assertions. See `currency-integration.log`. |

Runtime cause: `java.net.SocketException: Operation not permitted` while
`EmbeddedPostgresAutoConfiguration` creates the datasource. The integration
runner exits 1. These 39 cases are environment-blocked, not successful tests or
skips. They must run in a socket-enabled test environment before claiming
runtime integration coverage.

Offline migration execution uses PostgreSQL single-user mode. The harness
replaces `CREATE INDEX CONCURRENTLY` with ordinary index creation and sets the
search path before migrations. It therefore proves SQL/schema/fixture behavior,
not concurrent-index execution or Flyway orchestration. Logs and the exact
independent runner scripts remain under `/tmp/currency-independent`.

## Code quality and boundaries

| Check | Finding |
| --- | --- |
| Source ownership | Known currency comes from charge, payment intent, approved request, PURCHASE choice, transfer, guest order, point top-up/order, or fixed point program. |
| Historical adjustment ownership | `RevenueLedgerServiceImpl.java:389` and line 620 copy original currency directly. `LegacyTuitionCreditService.java:107` does the same. None substitutes current country. |
| Canonical casing | `src/main/java/com/moovpark/moovparkbackend/utils/CurrencyResolver.java:24` uses `sourceCurrency == null ? null : sourceCurrency.toUpperCase(java.util.Locale.ROOT)`. All new receipt builders and shared positive revenue builder call it. Source records are unchanged. |
| Minimum change | Nullable fields, an additive migration, existing writer arguments, and one helper reused across writers. No currency grouping, FX, report contract, or historical backfill was added. |
| Existing behavior | Exact monetary, custody, commission, scope, idempotency, debt, and free-transaction assertions remain green. This proves the tested service branches, not concurrent transaction semantics. |
| Layer coverage | Domain/service payloads and real PostgreSQL constraints have concrete assertions. No HTTP route changed. HTTP, ORM, and Flyway runtime behavior remain outside the offline proof. |
| Guidelines | User-supplied AGENTS.md, coding-guidelines, tlc-spec-driven validation/coding principles, and docs-writer were applied. No CONTRIBUTING.md was found in this backend. |

## Edge cases and readiness

- Unknown originals and old overloads retain NULL, including negative lines.
- USD remains USD for a VN partner; current country does not relabel evidence.
- Every mixed registration/transfer revenue portion has the expected currency.
- Lowercase/mixed-case source currency is canonicalized without editing source.
- Turkish locale does not turn `idr` into `İDR`.
- Matching NULL adjustments and unrelated invoice metadata updates remain valid.
- Monetary writes must pause during V104 rollout and writer replacement.
  After known-currency writes, a rollback binary must preserve currency fields
  and explicit writer overloads. The spec documents this compatibility boundary.

There are no remaining implementation gaps or surviving mutants in the reviewed
scope. Requirement statuses can be marked verified for offline acceptance:
CURRENCY-01 (AC1–2/6), CURRENCY-02 (AC3–4), and CURRENCY-03 (AC5). The verifier
left `spec.md` unchanged, as authorized; the orchestrator owns status updates.

No execution lesson was recorded. The remaining runtime blocker is the sandbox
socket policy; there is no remaining acceptance gap, spec-precision gap,
surviving mutant, or implementation deviation to distill. Runtime verification
remains required before release evidence is complete.
