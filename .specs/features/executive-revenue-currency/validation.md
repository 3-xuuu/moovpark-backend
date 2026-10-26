# Executive revenue currency validation

## Verdict: PASS for offline acceptance

Date: 2026-10-23. Independent verifier reviewed all six acceptance criteria against
working changes based on `28a533443d12554c9b15d376fd6988ccec287a89`. Runtime HTTP,
Hibernate binding and isolation remain unverified because the integration context
could not start. The spec explicitly permits this pending runtime gate.

The complete per-check assertion mapping and independent execution evidence is in
[the verification report](../../../.checks/executive-revenue-currency.verified.md).

## Measured gates

| Gate | Result |
| --- | --- |
| All main/test Java | Author `setup.py` compile gate exits 0 for both source sets; logs inspected independently. Existing deprecation warnings remain. |
| Independent focused JUnit | 31 passed, 0 failed/skipped: 19 new cases and 12 existing executive service cases. Named identifiers in `verifier-focused.log`. |
| Independent broad financial/executive JUnit | 266 passed, 0 failed/skipped, 24 classes; named identifiers in `verifier-units.log`. Headless JVM property required by existing XLSX/font code. |
| Actual annotation SQL | PostgreSQL 16.15 single-user, actual guard and signed aggregate annotations, fixture scope/bounds/NULL/zero/reversal/root-own assertions pass. |
| Independent isolated sensor | 5/5 faults detected: NULL guard, currency label, isolation annotation, root scope, inclusive lower date bound. Shared source/resource hashes unchanged. |
| Spring integration attempt | 16 discovered; 16 context startup failures, no integration assertion ran. EmbeddedPostgres socket creation fails with `Operation not permitted`. |
| Gradle wrapper | Blocked by read-only wrapper lock path under `/home/dat-tran/.gradle`; cached javac/JUnit fallback is measured, not a passing Gradle execution. |
| Whitespace | `git diff --check` exits 0. |

The new unit class has 16 methods, including a three-case bucket test and a
second two-case mixed-evidence test, totaling 19 cases. Existing tests were not
removed, skipped or weakened. The unfinished test was corrected to use the
actual payroll repository method, and helper mocks are created before the outer
Mockito stub begins. Assertions preserve the original intended behavior.

Six new integration cases cover selected USD with mixed unselected evidence,
fully reversed mixed history, NULL-only zero evidence, sibling authorization,
empty response and actual native-query scope/bounds. All remain runtime-pending;
source assertions do not count as executed HTTP/JPA evidence.

## Scope and preservation review

The guard runs only for REVENUE, after existing branch authorization, before
monetary aggregation. Its SQL scope and inclusive date bounds match revenueTrend.
All rows establish currency evidence, including NULL, zero and negative amounts.
Known USD remains USD independently of current partner country. Empty evidence
has no invented currency. Other metrics retain configured currency and existing
arithmetic/buckets. No writer, migration, FX conversion or historical edit was
introduced. Existing route roles and branch selection remain unchanged.

The snapshot annotation is independently asserted and discriminated by a
READ_COMMITTED fault. This proves configuration, not actual transaction behavior.

## Local evidence and limits

Local evidence directory: `/tmp/moovpark-executive-currency-check`.
`final-compile.log`, `verifier-focused.log`, `verifier-units.log`,
`verifier-sql.log`, `integration.log`, `gradle.log` and
`verifier-sensor/assessment.json` record exact results. These temporary logs are
local evidence, not portable repository artifacts.

The initial broad author run hit an existing XLSX/X11 error. A headless JVM rerun
passed all 266 cases; the independent verifier reproduced that passing result.
The sensor's initial SQL classifier read truncated output; full PostgreSQL logs
show the intended assertion errors, and the correction is recorded explicitly.

No commit, push, deployment or production database action occurred. C11/A14-02 as
a whole remains open for other readers, source-price snapshots, reconciliation,
frontend work and runtime proof.
