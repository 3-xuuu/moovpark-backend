# STATE

## Decisions

- Credit held for a pending online checkout is subtracted from every other spend path
  (full-credit, counter mixed payment, session top-up, transfer, balance API). Otherwise
  one credit could be spent twice while the gateway is still collecting.
- A missing invoice after the gateway reported success throws inside the transaction so the
  credit applications and the CONSUMED hold roll back. Returning `false` there would commit
  a credit debit with no invoice.
- `V119` owns its own immutability function instead of reusing
  `keep_legacy_point_review_immutable`, so the error message names the hold.

## Handoff

- **Feature**: tuition-credit-online-hold
- **Phase / Task**: Verify / online hold core (done); next slice is expiry-race and UI
- **Completed**: specification, design, V119, V120 (online mixed receipts), hold service,
  mixed checkout endpoint, webhook consume, cleanup release, expiry sweep job, availability
  exclusion across credit spend paths, unit tests, V119 PostgreSQL fixture, HTTP + PostgreSQL
  end-to-end (`TuitionCreditOnlineHoldIT` 7/7) and the two-checkout race
  (`TuitionCreditHoldRaceIT`).
- **In-progress** (file:line): `src/main/java/com/moovpark/moovparkbackend/services/TuitionCreditHoldService.java:1`
- **Focused gates**: `TuitionCreditHoldServiceTest`, `TuitionChargeServiceImplTest`,
  `TuitionCreditServiceTest`, `TuitionCreditPaymentServiceTest`, `TuitionCreditMixedPaymentTest`,
  `TuitionCreditTopUpServiceTest`, `EnrollmentTransferServiceTest`,
  `RegistrationPaymentCleanupTest`, `TuitionCreditMigrationIT` — all green.
- **Full gate**: `bash gradlew --offline test` → 2343 tests, 2341 passed, 1 skipped,
  1 failed (`PointRewardsW6bFlowIT`, passes when run alone → pre-existing flake, unrelated to
  this feature).
- **Next step**: browser/device verification of the credit picker just added in family-web and
  the family app, then representative data and rollout evidence.
- **Blockers**: none for Gradle. Run it as `bash gradlew` — `gradlew` is not executable here.
  The old "wildcard IP" and "socket blocked" blockers did not reproduce on 2026-10-29;
  EmbeddedPostgres starts and HTTP MockMvc suites run.
- **Uncommitted files**: online-hold spec/design/source/tests/V119/V120/fixtures; V116
  review tests/spec/docs; unrelated CRM files owned by existing work.
- **Branch**: feat/email-crm
