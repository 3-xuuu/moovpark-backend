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

- **Feature**: tuition-installment-debt
- **Phase / Task**: Execute / persistence foundation complete; service slice next.
- **Completed**: product decisions, specification, design, V121 append-only allocation table,
  deferred scope/total checks, immutable receipt evidence, and PostgreSQL fixture.
- **Focused gate**: `TuitionCreditMigrationIT` 6/6 passed on embedded PostgreSQL.
- **Commit**: `407a7a89 feat(tuition): add installment allocation foundation`.
- **Next step**: add allocation entity/repository and `TuitionInstallmentService` balance and
  idempotent collection logic with spec-derived unit tests.
- **Blockers**: none. Gradle needs a writable temporary user home and runs outside the sandbox.
- **Uncommitted files**: only this handoff update.
- **Branch**: audit/installment-debt
