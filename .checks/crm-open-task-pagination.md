# CRM open-task pagination

Sources:

- `../../docs/CRM_EMAIL_PLAN.md` - CRM-07 and CRM-AC04 requirements.
- Conversation - continue from CRM-06 and commit CRM-07 separately.

## Out of scope

- Contact timeline pagination remains CRM-08.
- Contact-list filters, URL state, sorting, and loading feedback remain CRM-09 through CRM-12.
- Task creation, completion semantics, and CRM authorization do not change.

## Landing

Reuse the existing CRM `PageResult`, Spring Data pagination, follow-up load-more pattern,
and existing task cards. The endpoint keeps page 0 and size 50 as compatibility defaults.
No schema, dependency, or irreversible contract migration is added.

## Checks

### S1 - Bounded open-task pages and incremental UI loading · 7 files · 95 KB · ~24k

**C1** - Open tasks return a bounded page ordered by due date with the server total.
Proof: `bash gradlew test --tests com.moovpark.moovparkbackend.services.crm.CrmFlowIT.openTasksArePagedAndOrdered`

**C2** - The tasks endpoint accepts zero-based `page` and bounded `size`, defaulting to page 0 and size 50.
Proof: `bash gradlew test --tests com.moovpark.moovparkbackend.services.crm.CrmFlowIT.openTasksArePagedAndOrdered`

**C3** - The follow-ups screen displays the server task total and can append every later task page without duplicates.
Proof: `npx eslint 'src/app/admin/(dashboard)/crm/follow-ups/_components/follow-ups-client.tsx' src/services/crm.service.ts src/dictionaries/admin/crm.ts`

## Swept

- validation: existing Spring page validation pattern and service size clamp apply.
- failure modes: later-page failure keeps loaded tasks and exposes the existing error toast.
- idempotency and retry: task reads are idempotent; load-more retries the same page.
- authorization: existing `@PreAuthorize(SALES)` remains unchanged.
- concurrency and ordering: due-date ordering gains task-id tie-breaking for stable pages.
- data lifecycle: no writes or retention changes.
- external-dependency failure: no external dependency.
- state transitions: task completion still removes the completed task locally.
- observability: existing API error handling remains unchanged.

## Coverage

| Set (size) | Member -> proof | Unproven |
| --- | --- | --- |
| task page positions (2) | first page C1/C2 · later page C1/C3 | - |
| task loading outcomes (2) | success C3 · failure C3 | - |

- Claims naming a route or response shape: C1, C2 - C1/C2 cross the service and repository boundary; focused lint proves the typed web binding.
- C3 includes both append and retry branches in the reviewed screen; this repo has no component-test runner for this screen.

## Handoff

One slice, approximately 24k source tokens. Build stays in this agent.
A fresh verifier checks both repository diffs and reruns every proof after commits.
No push, deployment, or production writes.
