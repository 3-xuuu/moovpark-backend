# Tuition installment debt context

**Gathered:** 2026-10-31
**Spec:** `.specs/features/tuition-installment-debt/spec.md`
**Status:** Ready for design

## Feature Boundary

One tuition charge may be collected through several arbitrary positive payments. The
system preserves every receipt, rejects overpayment, and closes the charge only when
the allocated receipts equal the original charge total.

## Implementation Decisions

### Payment amount

- A payer may choose any positive amount up to the current outstanding amount.
- The system rejects, rather than silently caps, an amount above the outstanding amount.

### Enrollment access

- Partial payment does not decide whether a student may attend.
- Attendance access remains a separate center policy and is out of scope.

### Agent's Discretion

- Exact table and service names may follow existing tuition accounting conventions.
- The first backend slice may expose one payment channel while keeping the allocation
  model channel-neutral.

### Declined / Undiscussed Gray Areas -> Assumptions

- The first slice supports staff-recorded cash or bank-transfer receipts. This reuses
  existing evidence rules and avoids inventing partial gateway-capture behavior.
- No installment schedule, promised dates, late fee, reminder, or automatic debit is
  created. Those are separate product features.

## Specific References

Use existing `TuitionCharge`, `Invoice`, mixed-payment evidence, row-lock, and
idempotency patterns.

## Deferred Ideas

- Parent-created partial online checkout.
- Fixed installment schedules and reminders.
- Center policy for access after partial payment.

