# Royalty currency evidence validation

## Validation: PASS for bounded offline acceptance

Date: 2026-10-24. Verifier: independent sub-agent; author and verifier differ.
Spec: `.specs/features/royalty-currency-guard/spec.md`.
Reviewed surface: working changes on `audit/sprint1-p0`, based on `28a53344`.
Only the calculator, royalty recomputation, royalty estimate, and their new tests
belong to this slice. Pre-existing executive changes remain outside its diff.

All six criteria have passing offline proof. Runtime acceptance remains pending:
13 Spring integration cases fail context initialization before assertions.
This verdict does not qualify Flyway/JPA, Spring Security, transaction rollback,
source query binding/isolation, or deployment.

## Task completion and gates

| Gate | Independently observed result |
| --- | --- |
| Full Java compilation | Inspected `compile.log`: main compile 0 and test compile 0. `setup.py` uses Java 21, `-parameters`, Lombok processing, and cached dependencies. The verifier did not repeat whole-tree compilation. |
| Focused JUnit | Independently ran the six royalty/calculator/settlement classes: 88 passed, zero failed/skipped/aborted. |
| Broad JUnit | Independently ran the author's exact `broad-classes.txt`: 350 passed across 33 classes, zero failed/skipped/aborted. This includes all 88 focused cases; counts are not added. |
| New cases | Two new unit classes contribute 25 cases: eight calculator and 17 royalty cases. The selected broad gate contains 325 existing cases. Four new Spring cases remain unexecuted. |
| Spring integration attempt | Inspected author `integration.log`: 13 discovered, 13 context initialization failures, zero assertions executed. Four RoyaltyCurrencyIT and nine existing SettlementCurrencyIT cases. Root cause at line 2571: `java.net.SocketException: Operation not permitted` in embedded PostgreSQL. |
| Gradle | Author wrapper attempt cannot write its lock under the read-only Gradle home. Cached javac/JUnit results are the measured fallback; no successful Gradle build is claimed. |
| Whitespace | `git diff --check` returns zero. |

No existing test was changed, removed, skipped, or weakened. The initial author
HTTP harness lacked `-parameters`; the corrected full compile passes the exact
original HTTP assertions. A verifier command typo failed discovery before a test
ran; the corrected rerun above is the measured result.

## Spec-anchored outcome mapping

All new unit paths below begin at
`src/test/java/com/moovpark/moovparkbackend/services/royalty/`.

| Criterion | Located assertion and spec outcome | Result |
| --- | --- | --- |
| AC1, stored source currency and unchanged amounts/scope | `PlatformFeeCurrencyTest.java:54` uses `assertThat(a.currency()).isEqualTo("USD")`; :55 checks exact transaction date; :56 checks root ID 1; :57 checks rate `0.05`. :60 and :62 require total base `60` and fee `3` for invoice 100/refund -40. :63–64 verify the unchanged root-plus-branch query arguments. :90–93 assert counter currency NULL, base `70`, fee `3.5`, and `isKey=true`, with exactly one entry excluding bundled and guest keys. | PASS, source/repository-runtime scope remains pending |
| AC2, unknown/mixed evidence and per-root validation | `PlatformFeeCurrencyTest.java:72` requires unknown raw currency to remain unchanged; :73 and :80 call the exact-code helper at :134–135, `assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.getErrorCode()).isEqualTo("ROYALTY_CURRENCY_REVIEW_REQUIRED"))`. Inputs include NULL/empty/space, zero and net-zero mixed history. :105–106 requires `containsExactly("USD", "VND")` for different eligible roots. `RoyaltyCurrencyTest.java:92–97` rejects mixed/unknown estimate and refresh, retains VND/zero snapshot, and verifies no successful period save. | PASS |
| AC3, read-only estimate and empty/eligibility behavior | `RoyaltyCurrencyTest.java:69` asserts `assertThat(result.currencyCode()).isEqualTo("USD")`; :70–72 requires gross `60`, fee `3`, status ESTIMATED; :73 verifies no save. :81–84 requires NULL currency, zero gross/fee, no save for empty sources. Existing `src/test/java/com/moovpark/moovparkbackend/services/impl/SettlementServiceImplTest.java:281–283` requires an ineligible center's false applicability/null current/no calculation; :297 retains Hyper License eligibility; :306–307 requires branch false applicability/empty history. | PASS |
| AC4, draft currency, integer formula, adjustments | `RoyaltyCurrencyTest.java:104` asserts `assertThat(result.getCurrency()).isEqualTo("USD")`; :105–108 requires gross `60`, fee `3`, rate `5`, DRAFT status. :116–123 requires refreshed USD with rounded gross `101`, fee `5`, and close metadata. :132–136 requires both refresh and close to reject the two zero-sum VND adjustments against USD sources, retaining VND/DRAFT and no save. :156–159 requires empty draft SGD, zero gross, adjustment `100`, fee `5`. :145–148 preserves negative gross `-100`, adjustment `20`, zero fee, USD. | PASS |
| AC5, frozen snapshots, collection, invalid writes | `RoyaltyCurrencyTest.java:178` asserts `assertThat(report.current().currencyCode()).isEqualTo("SGD")`; :179–183 requires gross `120`/fee `6` and identical history/current for both CLOSED and COLLECTED, with no calculator use. :191–197 requires collection to retain USD/gross `100`/fee `5`, set COLLECTED/proof `proof`, and call affiliate accrual with that resulting period. :165–168 requires invalid close/adjustment to throw, retain DRAFT, and prevent period save. Runtime rollback assertions exist in `src/test/java/com/moovpark/moovparkbackend/security/RoyaltyCurrencyIT.java:45` (new draft absent), :55 (adjustment absent), and :58–61 (DRAFT/VND/zero/closedAt NULL), but did not execute. | PASS offline; actual rollback pending |
| AC6, exact HTTP code and measured gates | `RoyaltyCurrencyTest.java:206–208` requires HTTP 200 with USD/gross `100`/fee `5`; :211 asserts `.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(ERROR))`, where ERROR is the exact spec code. :221, :223 and :226 require HTTP 400 with that code on refresh/close/adjustment. Controller, service and exception advice are real in standalone MockMvc; repositories/context resolution are mocked. Compilation, regression counts and attempted integration are recorded above. | PASS offline; complete Spring request path pending |

## Reverse necessity mapping

| New tests | Spec anchor |
| --- | --- |
| Calculator invoice/refund metadata and amounts; unknown currency; mixed net-zero; counter-key evidence; different roots; empty sources | AC1–2 |
| Estimate known/empty/mixed; new draft; refresh/close formula; zero-sum adjustment; negative-base clamp; empty adjusted draft | AC2–4 |
| Invalid close/adjustment; frozen states; collection/affiliate snapshot | AC4–5 |
| Estimate HTTP success/error and admin refresh/close/adjustment errors | AC6 |
| Four integration scenarios: evidenced estimate/draft, failed creation rollback, failed adjustment/close rollback, frozen snapshot | AC3–6; runtime pending |

The shared assertion helpers enforce the exact spec-defined error code. No
assertion-free or speculative tests were introduced. Assertions on snapshot
values complement, rather than substitute for, the affiliate invocation check.

## Discrimination sensor

Nine independent behavior faults compiled and failed their intended assertions.
Each run discovered the same 25 new cases. Source copies and replacement class
files lived only under `/tmp/moovpark-royalty-currency-verifier`; each scratch
source/class directory was deleted after its run. No stash or worktree mutation
was used.

| Fault | Production location | Intended proof | Failing cases |
| --- | --- | --- | --- |
| Invoice USD becomes VND | `PlatformFeeCalculator.java:222` | source USD and NULL/blank evidence assertions | 6 |
| Refund USD becomes VND | `PlatformFeeCalculator.java:241` | both accrual currencies must remain USD | 1 |
| Counter key receives VND instead of unknown | `PlatformFeeCalculator.java:233` | `PlatformFeeCurrencyTest.java:90`, expected NULL | 1 |
| Mixed currencies accepted | `PlatformFeeCalculator.java:182` | mixed/net-zero raw and service guards | 2 |
| Blank currencies accepted | `PlatformFeeCalculator.java:182` | empty/space evidence guards | 2 |
| Per-root computeAll guard removed | `PlatformFeeCalculator.java:154` | unknown/mixed/counter monetary-consumer rejection | 5 |
| Draft keeps VND despite USD evidence | `RoyaltyServiceImpl.java:242` | new/refreshed/closed USD snapshot assertions | 3 |
| Zero-sum adjustment history no longer binds currency | `RoyaltyServiceImpl.java:223` | `RoyaltyCurrencyTest.java:132–136`, both operations must reject | 1 |
| Estimate relabeled VND | `SettlementServiceImpl.java:434` | known USD, empty NULL, unknown/mixed and HTTP outcomes | 7 |

Result: **9/9 killed, zero survivors**. The first sensor classification did not
recognize AssertJMultipleFailuresError for the counter-key case. Its output
showed the intended assertion failure (expected NULL, actual VND). The classifier
was corrected and the full nine-fault run was repeated successfully. This was a
sensor classification defect, not a surviving code mutation or a changed test.

SHA256 manifests of every file below `src/main` and `src/test` match before and
after the final run. Whole-tree `git status --porcelain=v1` also matches exactly.
The author updated already-dirty documentation while tests ran; no source or test
changed. The validation report was written only after the isolation check.

## Quality and remaining limits

- Production changes stay within three existing classes. No migration, route,
  dependency, monetary formula, source date query, or permission change was added.
- The currency helper serves several monetary consumers. Unknown counter-key
  currency remains visible in raw accruals and blocks totals intentionally.
- Frozen periods keep their historical currency; passing these checks does not
  certify historical snapshots were independently reconciled.
- Empty persisted drafts retain their stored unit. Existing integer royalty
  rounding and fee-base policy remain unchanged; they were not expanded here.
- Standalone MockMvc exercises real controller/service/advice behavior with
  mocked data access and no complete security/filter or transaction runtime.
- The four new Spring cases contain rollback/source/snapshot assertions, but
  none reached an assertion. Runtime rollback and query binding remain pending.
- No commit or deployment occurred. Git metadata is read-only.
- Guidelines followed: project AGENTS.md, coding-guidelines, and
  tlc-spec-driven/references/validate.md. No reusable feature failure, surviving
  mutation, or uncovered offline criterion was found, so no lesson was recorded.

Local evidence: `/tmp/moovpark-royalty-currency-verifier/focused.log`, `broad.log`,
`sensor.log`, `sensor.json`, per-fault compile/test logs, source manifests, and
porcelain snapshots. Author compilation and runtime-attempt evidence remains at
`/tmp/moovpark-royalty-currency-check/compile.log`, `main-compile.log`,
`test-compile.log`, `integration.log`, and `broad-classes.txt`.
