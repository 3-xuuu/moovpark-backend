# Talent parent requests, privacy, and blog

## Problem Statement
Parents need to discover centers and ask them to recruit tutors. Candidates need deletion controls. Talent content needs a shared blog category.

## Out of Scope
Production deployment, remote publication, deleting employment/payroll accounts, and a separate Talent CMS.

## Assumptions & Open Questions
| Assumption | Chosen default | Rationale |
| --- | --- | --- |
| Center visibility | Active centers with public slugs | Reuse public tenant identity |
| Parent requests | Private requests, center reviews before creating a draft job | Parent details must not become public |
| Candidate erasure | Anonymize Talent profile and application notes; remove owned files and saved jobs; cancel pending interviews | Preserve recruitment and placement references |
| Employment | Retain separately managed employment data | Talent erasure must not destroy payroll history |
| Blog | WordPress category moovtalent, main-site filtered URL | Reuse existing publishing system |

Open questions: None. User approved the recommendation on 2026-11-14.

## User Stories
Parents discover centers and submit tutoring needs. Centers review requests privately and create draft jobs. Candidates remove CVs or erase Talent data. Readers find Talent articles on the main site.

## Acceptance Criteria
- AC1: WHEN a visitor browses centers, the system SHALL return only active CENTER partners with nonempty public slugs, bounded pagination and public contact fields.
- AC2: WHEN a parent submits valid needs with consent, the system SHALL store a private PENDING request for the selected center, after bot and rate-limit checks; invalid or inactive targets SHALL be rejected.
- AC3: WHEN a center accesses requests, the system SHALL restrict access to its own requests; accepting a request SHALL create a DRAFT via existing recruitment guards, never auto-publish or copy parent contact into public job fields; repeated processing SHALL fail.
- AC4: WHEN an authenticated candidate deletes their CV, the system SHALL remove the stored file and clear their CV URL without changing another profile.
- AC5: WHEN a candidate confirms Talent erasure, the system SHALL remove CV/certificate files and saved jobs, erase identity/contact/tutoring fields and recruitment notes, cancel nonterminal interviews, and invalidate the deleted identity while preserving placement and employment references.
- AC6: WHEN an old token is used after identity recreation, the system SHALL reject it if its profileId differs from the current profile.
- AC7: WHEN users navigate the new screens, the system SHALL provide labeled forms, error/loading/empty/success states, explicit deletion confirmation, and Vietnamese/English copy with English fallback.
- AC8: WHEN readers select MoovTalent on the main blog or follow the Talent blog link, the system SHALL filter WordPress posts in category moovtalent and preserve existing categories and article routes.

## Requirement Traceability
| ID | Acceptance criteria | Status |
| --- | --- | --- |
| TALENT-1 | AC1–AC3 | implementing |
| TALENT-2 | AC4–AC6 | implementing |
| TALENT-3 | AC7 | implementing |
| TALENT-4 | AC8 | implementing |
