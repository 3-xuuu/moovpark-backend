-- Audit 2026-11-02: P2-5, P4-2, P4-6.
-- 1) P2-5: installment bank references must be unique per collector, like V93/V101.
ALTER TABLE invoices ADD COLUMN installment_charge_id INTEGER REFERENCES tuition_charges(id);
CREATE UNIQUE INDEX uq_installment_invoice_reference
    ON invoices(custodian_node_id, payment_method, payment_reference)
    WHERE installment_charge_id IS NOT NULL AND payment_reference IS NOT NULL;

-- 2) P4-2: V109 backfilled REGISTRATION_FEE/MOOVPASS_TOPUP only. Enrollment refunds and
-- transfers whose root has never held tuition credit also move exactly their gross in cash.
UPDATE revenue_ledger r
   SET cash_movement_amount = r.gross_amount
 WHERE r.cash_movement_amount IS NULL
   AND r.source_type IN ('ENROLLMENT_REFUND','ENROLLMENT_TRANSFER_IN','ENROLLMENT_TRANSFER_OUT')
   AND NOT EXISTS (SELECT 1 FROM tuition_credit_ledger c WHERE c.root_tenant_id = r.complex_id);

-- 3) P4-6: a correction part must fit inside the source top-up's paid points.
CREATE OR REPLACE FUNCTION check_legacy_point_allocation_correction_total() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE correction legacy_point_allocation_corrections%ROWTYPE; debit point_ledger%ROWTYPE; total INTEGER;
BEGIN
 SELECT * INTO STRICT correction FROM legacy_point_allocation_corrections WHERE wallet_id=NEW.wallet_id;
 SELECT * INTO STRICT debit FROM point_ledger WHERE id=correction.debit_ledger_id AND wallet_id=correction.wallet_id;
 SELECT COALESCE(SUM(p.points),0) INTO total FROM legacy_point_allocation_correction_parts p WHERE p.wallet_id=NEW.wallet_id;
 IF debit.paid_delta>=0 OR total<>-debit.paid_delta THEN
  RAISE EXCEPTION 'Corrected allocation must equal the disputed paid-point debit';
 END IF;
 IF EXISTS (
  SELECT 1 FROM legacy_point_allocation_correction_parts p
  LEFT JOIN point_topups t ON t.id=p.source_topup_id AND t.wallet_id=correction.wallet_id
    AND t.root_partner_id=correction.root_tenant_id
  WHERE p.wallet_id=NEW.wallet_id AND (t.id IS NULL OR t.paid_points<p.points OR NOT EXISTS (
   SELECT 1 FROM point_ledger source WHERE source.wallet_id=correction.wallet_id
    AND source.entry_type='TOPUP' AND source.ref_id=t.id AND source.paid_delta=t.paid_points
    AND source.id<correction.debit_ledger_id
  ))
 ) THEN RAISE EXCEPTION 'Corrected allocation source must exist in the wallet before the debit'; END IF;
 RETURN NULL;
END $$;

-- Keep the installment receipt's charge link immutable with the rest of its evidence.
CREATE OR REPLACE FUNCTION guard_installment_invoice() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS(SELECT 1 FROM tuition_charge_allocations WHERE invoice_id=OLD.id) THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Tuition installment receipt cannot be deleted'; END IF;
  IF (NEW.amount,NEW.currency_code,NEW.registration_request_id,NEW.partner_id,NEW.status,
      NEW.payment_method,NEW.payment_reference,NEW.custodian_node_id,NEW.confirmed_by,
      NEW.installment_charge_id)
     IS DISTINCT FROM
     (OLD.amount,OLD.currency_code,OLD.registration_request_id,OLD.partner_id,OLD.status,
      OLD.payment_method,OLD.payment_reference,OLD.custodian_node_id,OLD.confirmed_by,
      OLD.installment_charge_id) THEN
   RAISE EXCEPTION 'Tuition installment receipt evidence is immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
