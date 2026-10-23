# C11: preserve source currency on receipts and revenue

## Problem Statement

Invoice and RevenueLedger have amounts without currency. Changing a partner's
country can relabel old money. Existing tuition charges, payment intents,
approved top-ups, transfers, guest orders and point transactions already carry
currency evidence, but revenue writers discard it.

## Goals

Preserve that evidence on new records, copy it through monetary adjustments,
and retain unknown history without guessing a currency from today's country.

## Out of Scope

| Feature | Reason |
| --- | --- |
| Grouped reports, FX conversion, cash-movement accounting and frontend | Later C11/C12 work. Existing aggregate reports remain unsuitable for mixed currencies. |
| Historical backfill | Requires evidence review; no currency is inferred from present country. |
| Event/standalone pricing snapshots and manual registration without a charge | Their source price has no immutable currency evidence. New records remain explicitly unknown in this phase. |
| SaaS subscription invoices | Separate billing domain and currency policy. |

## Assumptions & Open Questions

Source currency is authoritative even if the partner's country differs.
NULL means unknown, never SGD/VND by default. Existing four-argument revenue
entry points remain available and explicitly produce unknown currency.
Open questions: none within this additive foundation.

## User Stories

### P1: Keep the unit of money fixed

Acceptance Criteria:

1. WHEN a known-currency transaction creates a receipt THEN its currency SHALL match its source: registration charge or registration payment intent, approved session top-up (online/manual/credit/points), transfer, guest order, and point top-up. Manual registration SHALL use the locked due charge when present. Direct paid staff top-up SHALL reuse the currency chosen for its PURCHASE lot.
2. WHEN those receipts or explicit-currency top-ups create revenue THEN every resulting line SHALL carry that currency, including both credit and new-money portions of a registration and transfer. Point top-up/redemption/refund and point spend offsets SHALL retain their source currency. USD evidence SHALL remain USD for a VN partner.
3. WHEN revenue is reversed, refunded, transferred out or converted from legacy credit THEN the negative line SHALL copy the original revenue currency, including NULL. Transfer-in lines SHALL carry the transfer's currency. No country lookup SHALL relabel these adjustments.
4. Existing rows SHALL keep NULL currency without amount changes. A source with no currency evidence and old revenue method signatures SHALL keep NULL. Zero/free transactions and current scopes, amounts, custody, commissions and idempotency SHALL preserve existing behavior.
5. Database currency values SHALL be NULL or three uppercase ASCII letters. Changing currency on an existing invoice or revenue row SHALL fail, including NULL-to-known and known-to-NULL. New negative revenue linked by reverses_entry_id SHALL reject a different original currency, including NULL mismatches. A matching NULL original SHALL remain permitted. Unrelated invoice metadata updates SHALL remain permitted.
6. WHEN a source contains a previously accepted lowercase/mixed-case currency THEN new receipt and revenue snapshots SHALL use uppercase with Locale.ROOT, without editing the source or historical rows. `usd` and `uSd` SHALL become `USD`; `idr` SHALL become `IDR`; NULL SHALL remain NULL. Raw lowercase database writes SHALL still fail AC5.

## Requirement Traceability

| Requirement ID | Story | Phase | Status |
| --- | --- | --- | --- |
| CURRENCY-01 | Preserve proven source currency and canonical casing (AC1–2,6) | Execute | Verified (offline; runtime blocked) |
| CURRENCY-02 | Preserve adjustments and unknown history (AC3–4) | Execute | Verified (offline; runtime blocked) |
| CURRENCY-03 | Additive database constraints (AC5) | Execute | Verified (offline; runtime blocked) |

## Execution Plan

1. Add V104 and nullable model fields; add source/adjustment currency regression tests and database fixtures.
2. Thread explicit currency through existing writers, preserving legacy overloads and source ownership checks. No report contract changes.
3. Compile all Java, run affected financial units, run migrations and SQL assertions offline, attempt runtime integration, obtain independent verification and update audit docs.

Files: Invoice, RevenueLedger, CurrencyResolver, RevenueLedgerService/Impl, existing registration,
session top-up, transfer, guest and point receipt writers, LegacyTuitionCreditService;
V104; affected service tests and currency SQL fixture; C11/audit documentation.
Three ordered deliverables; no separate tasks file.

## Success Criteria

Known source currencies survive receipt, revenue and adjustments; unknown
history stays unknown. Existing regression checks remain green. Database
fixtures prove shape, immutability and linked adjustment matching.

## Rollout and Rollback

No deploy, production migration or commit is part of this workspace change.
Pause monetary writes while applying V104 and switching all writers to the new
binary. Nullable columns preserve old inserts, but an old binary cannot create
a NULL-currency adjustment against a newly known-currency original. Do not run
mixed-version financial writes after enabling the new writers.
Before any known-currency write, binary rollback needs no data change. After
known-currency writes, rollback requires a compatibility binary that preserves
the currency fields and explicit writer overloads. Keep financial writes paused
until that binary is ready. Retain columns, recorded evidence and triggers;
do not drop data or weaken currency matching. Offline SQL does not establish
Flyway/Hibernate/API or concurrent transaction correctness.

## Verification

Independent [validation.md](validation.md) maps 6/6 criteria to concrete
assertions and kills 12/12 isolated behavior faults. All main/test Java
compiles; 374 focused service tests pass. A separate 101-case Turkish-locale
run passes and overlaps that total. All 104 migration SQL files and V101–V104
fixtures pass in fresh PostgreSQL single-user databases. The 39 selected
integration cases fail during Spring context creation from forbidden sockets,
before any assertion; no runtime pass is claimed. Source/test payload assertions
and database assertions are sufficient for this bounded offline acceptance,
not for release. Reader grouping, unknown pricing sources, historical review
and frontend remain outside the delivered foundation.
