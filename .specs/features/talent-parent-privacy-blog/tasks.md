# Tasks

## Test Coverage Matrix
| Layer | Coverage |
| --- | --- |
| Backend | Security integration tests for ownership, erased state, request lifecycle and validation |
| Web | TypeScript, focused ESLint, browser flows |

## Gate Check Commands
Backend: bash gradlew test --tests '*TalentPrivacyIT' --tests '*TalentParentRequestIT'
Web: npx tsc --noEmit and focused npx eslint; browser checks with Playwright.

## Execution Plan
T1, T2, T3, T4, T5, T6 in order. Dependencies below are authoritative.

## Task Breakdown

### T1: Candidate privacy API
Status: complete; TalentPrivacyIT passed (2 tests)
Where: Talent privacy service, self controller, repositories, JWT filter, security tests
Depends on: none
Tests: AC4–AC6 outcome checks
Gate: Backend

### T2: Center request API
Status: complete; TalentParentRequestIT passed (3 tests)
Where: Center DTO/service/controller, request entity/repository/migration, security endpoints, tests
Depends on: none
Tests: AC1–AC3 outcome checks
Gate: Backend

### T3: Candidate privacy UI
Status: pending
Where: Talent profile privacy component and service
Depends on: T1
Tests: AC7 outcome checks
Gate: Web

### T4: Center discovery and request UI
Status: pending
Where: Talent centers routes, navigation, recruitment request panel
Depends on: T2
Tests: AC7 outcome checks
Gate: Web

### T5: Shared Talent blog category
Status: pending
Where: Blog category mapping/filter and Talent navigation
Depends on: none
Tests: AC8 outcome checks
Gate: Web

### T6: Independent validation
Status: pending
Where: Cross-layer checks and validation report
Depends on: T3, T4, T5
Tests: AC1–AC8 outcome checks
Gate: Backend and Web
