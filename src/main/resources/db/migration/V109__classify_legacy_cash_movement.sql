-- C12: tuition credit can be reused only through registration and session top-up receipts. A root that has never held any tuition
-- credit cannot have reused credit, so for such roots the signed gross of those two sources is exactly the money received, and
-- recording it makes the custody readers (which now sum cash_movement_amount) agree with what they summed before.
-- Rows of roots that have tuition credit stay NULL: their cash meaning cannot be proved from gross alone, and the readers report
-- CUSTODY_CASH_REVIEW_REQUIRED for them until they are reconciled. Other sources equal gross by nature and need no backfill.
UPDATE revenue_ledger r
   SET cash_movement_amount = r.gross_amount
 WHERE r.cash_movement_amount IS NULL
   AND r.source_type IN ('REGISTRATION_FEE', 'MOOVPASS_TOPUP')
   AND NOT EXISTS (SELECT 1 FROM tuition_credit_ledger c WHERE c.root_tenant_id = r.complex_id);
