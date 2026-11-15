# Validation: PASS

**Feature**: MoovTalent parent requests, privacy and blog

**Verdict**: PASS. Independent code review, fault injection and browser checks passed. The implementation author attached the final post-fix build result (exit 0) after the independent review concluded.

**Date**: 2026-11-15
**Verifier**: independent sub-agent; implementation author and verifier are different agents.
**Backend range**: `170dab86..d922d1e1`.
**Web range**: `dcafd255^..46ec707b`.

## Acceptance evidence

Paths below are relative to the named repository.

| AC | Evidence | Result |
| --- | --- | --- |
| AC1 | Backend `src/test/java/com/moovpark/moovparkbackend/security/TalentParentRequestIT.java:46`: `jsonPath("$.content.length()").value(1)` and `jsonPath("$.size").value(20)` after fixtures for suspended, non-CENTER, empty/null-slug and child partners. The same test asserts inactive detail/request rejection and negative-page rejection. `repositories/PartnerRepository.java:43` applies the corresponding public-only query. | PASS; final parent suite is green. |
| AC2 | Backend `TalentParentRequestIT.java:59`: persisted name/subject equal submitted values and status equals `PENDING`, with null job and recorded consent. `TalentParentRequestIT.java:76` asserts bot rejection; `TalentParentRequestIT.java:84` asserts HTTP 429 before bot verification. Controller `controllers/TalentCenterController.java:36` applies both form and tenant limits around bot verification. | PASS. |
| AC3 | Backend `TalentParentRequestIT.java:101`: another center's accept is rejected and job count/status remain unchanged. `TalentParentRequestIT.java:107` asserts draft ownership/state and absent parent contact; repeated accept is rejected and explicit reject persists `REJECTED`. `repositories/TalentParentRequestRepository.java:11` locks the owned row during transitions. | PASS. |
| AC4 | Backend `TalentPrivacyIT.java:43`: successful own-CV deletion returns 204, clears the URL and leaves the other profile's URL unchanged. The test verifies `deletePrivateFile` for the owned file. `TalentPrivacyIT.java:57` verifies storage failure preserves retryable identity/file-reference state. | PASS. |
| AC5 | Backend `TalentPrivacyIT.java:95` through `:125`: exact assertions clear identity/contact/tutoring fields, certificate rows, saved jobs and recruitment notes; cancel the pending interview; remove only the erased candidate's OTP; preserve converted employment, teacher, hired stage and placement fee/reference. | PASS. |
| AC6 | Backend `TalentPrivacyIT.java:128`: old bearer returns 401 after recreation; the replacement profile's bearer returns 200. `security/JwtService.java:104` checks the live profile ID. Write-side lookup locks the profile; `models/TalentProfile.java:29` adds optimistic versioning for other stale writers. | PASS. |
| AC7 | `/tmp/playwright-test-talent-final.js:27` waits for the load error, `:29` waits for empty results after retry, `:35` asserts invalid form before consent, `:37` asserts submitted consent/subject, `:38` asserts no horizontal overflow at 375/1280, `:41` asserts CV deletion, `:43` asserts erasure is disabled before confirmation, and `:44` asserts erasure/logout. `:75` and `:79` assert admin draft prefill/payload; `:80` excludes parent name/phone/email. Source inspection confirms Vietnamese/English labels and fallback branches. `/tmp/talent-browser-results.json` records PASS. | PASS with mocked API responses. |
| AC8 | Web `scripts/verify-talent-blog.ts:3` through `:14`: 12 exact helper assertions preserve existing categories, normalize localized slugs, prefer MoovTalent, and reject inherited object keys. `src/app/(main)/blog/page.tsx:23` passes the selected category; `BlogClient.tsx:24` filters posts; article links stay `/blog/[slug]`. `TalentFooter.tsx` links to the main-site category. | PASS; helper, source and final build checks passed. |

## Gate checks

- Independent isolated backend baseline: `bash gradlew test --tests '*TalentPrivacyIT' --tests '*TalentParentRequestIT' --tests '*TalentVerificationIT'`: 7 tests passed, zero failures, zero skips.
- Strengthened real-tree backend suite: 9 tests passed, zero failures, zero skips. Final parent-only rerun also passed after the directory fixture expansion.
- Final blog helper baseline: 12 assertions passed after transpiling the unchanged helper and unchanged test assertions into an isolated scratch directory.
- Browser: public error/retry/empty states, consented request, mobile widths, CV erasure, explicit confirmation/logout and admin review-to-draft passed against mocked APIs. This does not claim a live browser-to-backend end-to-end run.
- Final production web build after the Map lookup fix passed (exit 0), including TypeScript and 176 generated pages. Command: `npm run build -- --webpack` in an isolated source copy. Evidence: `evidence/web-build.txt`; full transient log: `/tmp/talent-final-build.log`.
- Existing unrelated web landing/navbar/main-dictionary changes were preserved. Existing lint failures in the recruitment files were compared against the pre-feature baseline by the author; the feature's new files passed focused lint.

## Discrimination sensor

All mutations ran only in verifier-owned scratch copies. Six behavior mutations were killed.

| Mutation | Evidence | Result |
| --- | --- | --- |
| Omit grade-level erasure | Strengthened `TalentPrivacyIT.erasureRemovesIdentityAndRejectsOldTokenAfterRecreation`: expected null, actual `PRIMARY`. | KILLED |
| Skip bot verification | `TalentParentRequestIT.botRejectionDoesNotPersistParentData`: expected 400, actual 200. | KILLED |
| Return `All` for the Talent query | Blog assertion expected `MoovTalent`, actual `All`. | KILLED |
| Remove localized category suffix handling | Blog assertion expected `MoovTalent`, actual `Technology`. | KILLED |
| Remove Talent category priority | Blog assertion expected `MoovTalent`, actual `Technology`. | KILLED |
| Restore inherited-key lookup behavior | Blog assertion expected `All`, actual `Object` constructor. | KILLED |

The backend mutant suite ran 8 tests and failed exactly the two expected tests. The original backend baseline passed. Backend production-file SHA-256 values and porcelain state matched the pre-sensor baseline. Web porcelain changed only for the author's acknowledged helper/test fix; the verifier never edited real implementation or test files. Scratch directories were discarded. Detailed transient evidence: `/tmp/talent-verifier-results.json`, `/tmp/talent-verifier-baseline.log`, `/tmp/talent-verifier-mutants.log`.

## Review findings resolved

1. The original ordinary-object blog map accepted inherited names. `blogCategoryFromQuery('constructor')` returned a function, which could not be serialized into the client component. The author replaced the map with `Map`; inherited-name regression assertions now pass and kill the restored fault.
2. Initial verification omitted bot/rate rejection, cross-center accept, detailed erasure state and preserved employment references. The author added exact outcome assertions. The strengthened suite passed; both injected backend faults were detected.

## Privacy boundary

Deletion covers currently referenced Talent files at their origin and the scoped Talent profile/recruitment fields. It does not delete separate employment/payroll accounts. Old CDN copies previously cached as public/immutable, backups, external interview-provider retention and historical uploads already orphaned before this feature are not proven purged. New Talent uploads use `private, no-store, max-age=0` (`services/impl/GcsFileServiceImpl.java:170`). Production cleanup is outside this local implementation's verified scope; no claim of complete historical storage/CDN erasure is justified.

## Completion

All local implementation and verification tasks are complete. The independent reviewer authored the acceptance review and sensor findings. The implementation author attached the final mechanical build result. Durable gate summaries are in `evidence/`. Production deployment and historical CDN/storage cleanup were not performed. No unresolved implementation defect was found after the blog map fix.
