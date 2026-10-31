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
- **Phase / Task**: Execute / allocation service complete; staff API slice next.
- **Completed**: V121 persistence and PostgreSQL fixture, JPA mapping, locked outstanding
  calculation, exact close-to-PAID behavior, receipt scope validation, and idempotent replay.
- **Focused gates**: `TuitionInstallmentServiceTest` 7/7 and `TuitionCreditMigrationIT` 6/6.
- **Commits**: `beba5ed1` persistence foundation, `d6d99691` JPA mapping; service commit is current HEAD.
- **Next step**: create a staff cash/bank receipt in the same transaction, call allocation service,
  expose the authorized endpoint, then add HTTP and concurrent-collection tests.
- **Blockers**: none. Gradle needs a writable temporary user home and runs outside the sandbox.
- **Uncommitted files**: none after the service commit.
- **Branch**: audit/installment-debt
