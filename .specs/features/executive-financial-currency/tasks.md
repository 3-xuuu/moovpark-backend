# Executive financial currency tasks

## Task Breakdown

### T1: Guard matrix receivable and staff ratio source currencies.
Status: complete for offline implementation; runtime acceptance pending.
Depends on: none.
Files: TuitionChargeRepository.java, PayrollItemRepository.java,
ReceivableMetricProvider.java, StaffCostRatioMetricProvider.java;
new ExecutiveFinancialCurrencyTest.java and ExecutiveFinancialCurrencyIT.java;
new financial-currency SQL fixture/assert files and this feature's spec/tasks.
Tests: AC1–8 in spec.md; service, standalone HTTP, real SQL and attempted Spring.
Gate: compile all Java; focused JUnit; financial/issuance regressions;
actual-query PostgreSQL fixture; record integration result without masking errors.
Done when: AC1–7 have offline assertions and AC8 gates have measured outcomes.
Commit: fix(executive): guard receivable and staff cost currencies.
### T2: Verify independently and document frontend error contracts.
Status: complete for bounded offline verification and API handoff.
Depends on: T1.
Files: feature validation.md, docs/CURRENCY_C11.md,
docs/BUSINESS_AUDIT_2026-10-19.md, docs/CLASS_CANCELLATION_A5_02.md,
workspace docs/BUSINESS_AUDIT_CODEX_STATUS.md.
Tests: independent AC1–8 evidence and isolated mutations.
Gate: verifier PASS for offline scope; record blocked runtime honestly;
validate_spec.py, validate_tasks.py, validate_state.py and git diff --check.
Done when: measured results, READY API contract and remaining limits are recorded.
Commit: docs(audit): record executive financial currency verification.

## Scope and assumptions

No frontend, migration, writer, financial amount, date-filter, or permission
changes. Keep all existing working changes. Git metadata is read-only, so local
commits are unavailable. No push, deploy, or real database mutation.

## Test Coverage Matrix

| Layer | Criteria | Proof |
| --- | --- | --- |
| Providers | AC1, AC2, AC4, AC5, AC6 | Unit values/errors/transaction annotation |
| Repository | AC3, AC6 | Actual annotation SQL on PostgreSQL fixtures |
| HTTP | AC7 | All four existing routes with real service/advice and mocked persistence |
| Runtime | AC8 | Compile and attempt Spring integration; report startup failure separately |

## Gate Check Commands

Cached Java/JUnit runner under `/tmp/moovpark-executive-financial-currency-check/`:
`python3 setup.py`, `python3 run.py <test-class>`, `python3 broad.py`.
Run repository annotation SQL through `python3 sql.py`; use absolute paths when
invoking these temporary scripts. No skipped tests. Record command exit codes.

## Execution Plan

```text
T1 -> T2
```
