# Executive matrix receivable and staff cost currency guards

## Problem Statement

Matrix revenue has a currency guard, but overdue receivables and staff cost
ratios still aggregate source amounts without checking their units. A VND
matrix can publish USD debt or divide USD payroll by VND revenue.

## Goals

Guard contributing overdue charges and payroll/revenue evidence before matrix
aggregation. Preserve amounts, date filters, missing-data semantics, shared
matrix currency, access scope, and HTTP/export contracts.

## Out of Scope

KPI targets, staff cost trend, grouped currency reports, FX, cash/custody C12,
source-price changes, new schema, historical reconciliation, frontend, cache
freshness, payroll deduction formulas, or root/branch authorization changes.

## Assumptions & Open Questions

- Use `TuitionCharge.currencyCode` for current DUE charges with due_date before
  report end. Overdue is a stock, not a flow: earlier dates remain included.
  Paid, draft, cancelled, future-due and due_date NULL charges contribute zero
  and do not provide currency evidence. An overdue zero/negative amount does.
- Receivable evidence uses the aggregate's exact authorized branch list. That
  list already comes from executive scope; no additional repository root join.
- Payroll uses `PayrollItem.currency`, including zero/negative amounts, with
  the existing aggregate's selected branches, approved/locked/paid periods and
  inclusive outer previous-start through current-end period range. DRAFT and
  out-of-range periods do not participate. Period currency is not substituted.
- Ratio revenue uses the existing root/branch/time evidence query. Both payroll
  and revenue must match the configured matrix code; no currency relabeling.
- Add errors `EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED` and
  `EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED`, HTTP 400 via existing advice
  and async BusinessException propagation. No successful DTO changes.
- Each provider declares its own read-only REQUIRES_NEW/REPEATABLE_READ
  transaction. This does not create a shared snapshot across workers.
- Preserve all existing comments and other working changes. Git metadata is
  read-only; no commits or remote actions. Claude owns frontend and reads API.

Open questions: none for this bounded guard.

## User Stories

### P1: View matrix debt and cost ratios in verified units

Acceptance Criteria:

1. WHEN overdue evidence has exactly the configured code THEN the receivable provider SHALL preserve the snapshot amount and return NULL previousValue/delta; an empty branch SHALL remain missing and an existing zero aggregate SHALL remain zero.
2. IF contributing overdue evidence is NULL, blank, multiple codes or differs from configured code THEN the provider SHALL reject with EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED before aggregateOverdueSnapshotByBranch.
3. The overdue currency query SHALL select only authorized branches and current DUE rows with due_date strictly before report end, including dates before report start and zero/negative rows; paid/draft/cancelled, future/boundary dates and NULL due dates SHALL remain excluded.
4. WHEN payroll and revenue evidence match the configured code THEN staff ratio SHALL retain 250/1000 = 25 percent, previous 100/500 = 20 percent and delta 25 percent; nonpositive revenue and missing data SHALL retain existing behavior.
5. IF either ratio source has NULL, blank, multiple codes or differs from configured code THEN staff ratio SHALL reject with EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED before either money aggregate, including zero/negative and previous-period evidence.
6. Payroll evidence SHALL preserve the aggregate's selected branches, LOCKED/APPROVED/PAID statuses and inclusive outer previous-start/current-end period range; DRAFT/outside/sibling rows SHALL not affect currency. Both providers SHALL declare readOnly=true, REQUIRES_NEW and REPEATABLE_READ.
7. WHEN either async provider fails with its currency error THEN matrix, overview, XLSX and PDF SHALL return HTTP 400 with the exact errorCode before rendering a file. Existing revenue errors, nonbusiness async failure behavior, scope and happy-path routes SHALL remain covered by unchanged regression tests.
8. Verification SHALL compile all main/test Java, run focused and financial regressions, execute actual annotation SQL on PostgreSQL, attempt Spring integration and run a fresh independent verifier. A context startup failure SHALL receive no runtime acceptance credit.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| FINCURRENCY-01 | Receivable evidence, AC1–3 | Verify | Verified offline by independent verifier; runtime pending |
| FINCURRENCY-02 | Payroll ratio evidence, AC4–6 | Verify | Verified offline by independent verifier; runtime pending |
| FINCURRENCY-03 | Consumer errors and verification, AC7–8 | Verify | Verified offline by independent verifier; runtime pending |

## Execution Plan

1. Add two evidence queries and provider guards. Derive unit, HTTP, SQL and
   Spring tests from AC1–8. Gate: full compile, focused then broad units,
   actual-query PostgreSQL and attempted Spring integration.
2. Run independent spec/assertion review with isolated mutations, update audit,
   currency docs and validation report. No commit while metadata is read-only.
   Intended commit: fix(executive): guard receivable and staff cost currencies.

## Success Criteria

Matrix/overview/exports reject unverified debt and staff cost units before
summing money. Known compatible sources preserve all existing amounts and
snapshot semantics. Runtime limits and remaining C11/C12 work stay explicit.
