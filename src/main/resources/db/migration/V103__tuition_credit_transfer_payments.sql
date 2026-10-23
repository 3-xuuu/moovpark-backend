-- C8: pay the positive class-transfer difference with existing tuition credit.
-- Preserve issuance transfer_id and every historical row; applied_transfer_id is a debit target.
ALTER TABLE tuition_credit_ledger ADD COLUMN applied_transfer_id INTEGER REFERENCES enrollment_transfers(id);
ALTER TABLE tuition_credit_ledger DROP CONSTRAINT ck_tuition_credit_kind;
ALTER TABLE tuition_credit_ledger ADD CONSTRAINT ck_tuition_credit_kind CHECK (
 (entry_type='TRANSFER_CREDIT' AND transfer_id IS NOT NULL AND exit_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND applied_transfer_id IS NULL AND amount>0)
 OR (entry_type='EXIT_CREDIT' AND exit_id IS NOT NULL AND transfer_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND applied_transfer_id IS NULL AND amount>0)
 OR (entry_type='CHARGE_APPLICATION' AND charge_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND applied_transfer_id IS NULL AND amount<0)
 OR (entry_type='LEGACY_POINT_CREDIT' AND exit_id IS NOT NULL AND point_migration_ledger_id IS NOT NULL
  AND transfer_id IS NULL AND charge_id IS NULL AND credit_entry_id IS NULL AND topup_request_id IS NULL AND applied_transfer_id IS NULL AND amount>0)
 OR (entry_type='TOPUP_APPLICATION' AND topup_request_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND charge_id IS NULL AND point_migration_ledger_id IS NULL AND applied_transfer_id IS NULL AND amount<0)
 OR (entry_type='TRANSFER_APPLICATION' AND applied_transfer_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND charge_id IS NULL AND topup_request_id IS NULL
  AND point_migration_ledger_id IS NULL AND amount<0));
CREATE UNIQUE INDEX uq_transfer_application_source ON tuition_credit_ledger(applied_transfer_id,credit_entry_id)
 WHERE applied_transfer_id IS NOT NULL;
ALTER TABLE invoices ADD CONSTRAINT ck_invoice_credit_transfer CHECK (
 enrollment_transfer_id IS NULL OR payment_method IS DISTINCT FROM 'TUITION_CREDIT' OR (
 amount IS NOT NULL AND amount>0 AND status IS NOT NULL AND status='CONFIRMED' AND confirmed_by IS NOT NULL
 AND partner_id IS NOT NULL AND registration_request_id IS NULL AND moov_pass_key_id IS NULL
 AND tuition_credit_charge_id IS NULL AND tuition_credit_topup_id IS NULL
 AND tuition_credit_amount IS NULL AND tuition_credit_payment_hash IS NULL
 AND custodian_node_id IS NULL AND payment_provider IS NULL AND payment_reference IS NULL AND bank_info_snapshot IS NULL));
CREATE OR REPLACE FUNCTION check_tuition_credit_application() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE original tuition_credit_ledger%ROWTYPE; spent NUMERIC(18,2);
BEGIN
 IF NEW.entry_type IN ('CHARGE_APPLICATION','TOPUP_APPLICATION','TRANSFER_APPLICATION') THEN
  SELECT * INTO original FROM tuition_credit_ledger WHERE id=NEW.credit_entry_id FOR UPDATE;
  IF NOT FOUND OR original.amount<=0
    OR original.root_tenant_id<>NEW.root_tenant_id OR original.student_id<>NEW.student_id
    OR original.currency_code<>NEW.currency_code OR original.source_revenue_id<>NEW.source_revenue_id
    OR original.custodian_node_id IS DISTINCT FROM NEW.custodian_node_id THEN
   RAISE EXCEPTION 'Tuition credit application must retain its issuance account, currency and funding';
  END IF;
  SELECT COALESCE(-SUM(amount),0) INTO spent FROM tuition_credit_ledger WHERE credit_entry_id=original.id;
  IF spent-NEW.amount>original.amount THEN RAISE EXCEPTION 'Tuition credit issuance overdrawn'; END IF;
 END IF;
 RETURN NEW;
END $$;

CREATE FUNCTION assert_credit_transfer_settlement(transfer_ref INTEGER) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE movement enrollment_transfers%ROWTYPE; receipt invoices%ROWTYPE; funded NUMERIC(18,2); parts INTEGER;
 student_root INTEGER; source_root INTEGER; destination_root INTEGER; destination_seller INTEGER;
 lot_total NUMERIC(18,2); lot_sessions INTEGER;
BEGIN
 SELECT * INTO movement FROM enrollment_transfers WHERE id=transfer_ref;
 SELECT * INTO receipt FROM invoices WHERE enrollment_transfer_id=transfer_ref AND payment_method='TUITION_CREDIT';
 IF movement.id IS NULL OR receipt.id IS NULL OR movement.difference<=0 OR movement.currency_code IS NULL
    OR movement.invoice_id IS DISTINCT FROM receipt.id OR receipt.amount IS DISTINCT FROM movement.difference THEN
  RAISE EXCEPTION 'Credit transfer requires its matching positive-difference receipt';
 END IF;
 SELECT root_tenant_id INTO student_root FROM students WHERE id=movement.student_id;
 SELECT COALESCE(p.parent_id,p.id) INTO source_root FROM classes c JOIN partners p ON p.id=c.partner_id WHERE c.id=movement.from_class_id;
 SELECT COALESCE(p.parent_id,p.id),c.partner_id INTO destination_root,destination_seller
 FROM classes c JOIN partners p ON p.id=c.partner_id WHERE c.id=movement.to_class_id;
 IF student_root IS DISTINCT FROM movement.root_tenant_id OR source_root IS DISTINCT FROM movement.root_tenant_id
    OR destination_root IS DISTINCT FROM movement.root_tenant_id OR receipt.partner_id IS DISTINCT FROM destination_seller THEN
  RAISE EXCEPTION 'Credit transfer must retain its student and class tenant';
 END IF;
 SELECT COALESCE(-SUM(amount),0),COUNT(*) INTO funded,parts FROM tuition_credit_ledger WHERE applied_transfer_id=transfer_ref;
 IF parts=0 OR funded<>movement.difference OR EXISTS(SELECT 1 FROM tuition_credit_ledger c WHERE c.applied_transfer_id=transfer_ref
    AND (c.entry_type<>'TRANSFER_APPLICATION' OR c.amount>=0 OR c.root_tenant_id<>movement.root_tenant_id
         OR c.student_id<>movement.student_id OR c.currency_code<>movement.currency_code)) THEN
  RAISE EXCEPTION 'Credit transfer must match its credit applications';
 END IF;
 SELECT COALESCE(SUM(lot_amount),0),COALESCE(SUM(quantity),0) INTO lot_total,lot_sessions FROM session_ledger
 WHERE ref_id=transfer_ref AND ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT');
 IF lot_total<>movement.destination_value OR lot_sessions<>movement.sessions
    OR EXISTS(SELECT 1 FROM session_ledger s WHERE s.ref_id=transfer_ref AND s.ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT')
      AND (s.entry_type IS DISTINCT FROM 'TRANSFER_IN' OR s.student_id IS DISTINCT FROM movement.student_id
           OR s.class_id IS DISTINCT FROM movement.to_class_id OR s.lot_currency IS DISTINCT FROM movement.currency_code
           OR s.quantity IS NULL OR s.quantity<=0 OR s.lot_amount IS NULL OR s.lot_amount<0
           OR s.ref_type='TRANSFER_GIFT' AND s.lot_amount<>0)) THEN
  RAISE EXCEPTION 'Credit transfer must match its destination session lots';
 END IF;
 IF movement.currency_code IN ('VND','IDR','JPY','KRW','ISK','XOF','XAF','GNF','CLP','PYG')
    AND movement.difference<>trunc(movement.difference) THEN
  RAISE EXCEPTION 'Credit transfer amount must use the currency minor unit';
 END IF;
END $$;

CREATE FUNCTION check_credit_transfer_settlement() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE transfer_ref INTEGER;
BEGIN
 IF TG_TABLE_NAME='tuition_credit_ledger' THEN transfer_ref=NEW.applied_transfer_id;
 ELSIF TG_TABLE_NAME='invoices' THEN
  IF NEW.payment_method='TUITION_CREDIT' THEN transfer_ref=NEW.enrollment_transfer_id; END IF;
 ELSIF TG_TABLE_NAME='session_ledger' THEN
  IF NEW.ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT','PRICED_TRANSFER') AND EXISTS(
     SELECT 1 FROM invoices WHERE enrollment_transfer_id=NEW.ref_id AND payment_method='TUITION_CREDIT') THEN transfer_ref=NEW.ref_id; END IF;
 ELSE
  IF EXISTS(SELECT 1 FROM invoices WHERE enrollment_transfer_id=NEW.id AND payment_method='TUITION_CREDIT')
     OR EXISTS(SELECT 1 FROM tuition_credit_ledger WHERE applied_transfer_id=NEW.id) THEN transfer_ref=NEW.id; END IF;
 END IF;
 IF transfer_ref IS NOT NULL THEN PERFORM assert_credit_transfer_settlement(transfer_ref); END IF;
 RETURN NEW;
END $$;
CREATE CONSTRAINT TRIGGER trg_credit_transfer_application AFTER INSERT ON tuition_credit_ledger
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_transfer_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_transfer_receipt AFTER INSERT OR UPDATE ON invoices
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_transfer_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_transfer_movement AFTER INSERT OR UPDATE ON enrollment_transfers
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_transfer_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_transfer_lot AFTER INSERT ON session_ledger
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_transfer_settlement();

CREATE FUNCTION guard_credit_transfer_receipt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.enrollment_transfer_id IS NOT NULL AND OLD.payment_method='TUITION_CREDIT' THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Credit transfer receipt cannot be deleted'; END IF;
  IF (NEW.enrollment_transfer_id,NEW.partner_id,NEW.amount,NEW.status,NEW.payment_method,NEW.confirmed_by,
      NEW.registration_request_id,NEW.moov_pass_key_id,NEW.tuition_credit_charge_id,NEW.tuition_credit_topup_id,
      NEW.tuition_credit_amount,NEW.tuition_credit_payment_hash,NEW.custodian_node_id,NEW.payment_provider,NEW.payment_reference,NEW.bank_info_snapshot)
     IS DISTINCT FROM
     (OLD.enrollment_transfer_id,OLD.partner_id,OLD.amount,OLD.status,OLD.payment_method,OLD.confirmed_by,
      OLD.registration_request_id,OLD.moov_pass_key_id,OLD.tuition_credit_charge_id,OLD.tuition_credit_topup_id,
      OLD.tuition_credit_amount,OLD.tuition_credit_payment_hash,OLD.custodian_node_id,OLD.payment_provider,OLD.payment_reference,OLD.bank_info_snapshot) THEN
   RAISE EXCEPTION 'Credit transfer receipt is immutable';
  END IF;
 ELSIF TG_OP='UPDATE' AND NEW.enrollment_transfer_id IS NOT NULL AND NEW.payment_method='TUITION_CREDIT' THEN
  RAISE EXCEPTION 'An existing receipt cannot be changed into a credit transfer';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_transfer_receipt_immutable BEFORE UPDATE OR DELETE ON invoices
 FOR EACH ROW EXECUTE FUNCTION guard_credit_transfer_receipt();

CREATE FUNCTION guard_credit_transfer_movement() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE receipt_id INTEGER;
BEGIN
 SELECT id INTO receipt_id FROM invoices WHERE enrollment_transfer_id=OLD.id AND payment_method='TUITION_CREDIT';
 IF FOUND THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Credit transfer cannot be deleted'; END IF;
  IF (NEW.id,NEW.root_tenant_id,NEW.student_id,NEW.from_class_id,NEW.to_class_id,NEW.tuition_plan_id,NEW.quote_hash,
      NEW.currency_code,NEW.sessions,NEW.paid_sessions,NEW.source_value,NEW.target_unit_price,NEW.catalog_value,
      NEW.destination_value,NEW.difference,NEW.actor_user_id)
     IS DISTINCT FROM
     (OLD.id,OLD.root_tenant_id,OLD.student_id,OLD.from_class_id,OLD.to_class_id,OLD.tuition_plan_id,OLD.quote_hash,
      OLD.currency_code,OLD.sessions,OLD.paid_sessions,OLD.source_value,OLD.target_unit_price,OLD.catalog_value,
      OLD.destination_value,OLD.difference,OLD.actor_user_id)
     OR NEW.invoice_id IS DISTINCT FROM receipt_id OR OLD.invoice_id IS NOT NULL AND NEW.invoice_id IS DISTINCT FROM OLD.invoice_id THEN
   RAISE EXCEPTION 'Credit transfer quote and settlement are immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_transfer_movement_immutable BEFORE UPDATE OR DELETE ON enrollment_transfers
 FOR EACH ROW EXECUTE FUNCTION guard_credit_transfer_movement();

CREATE FUNCTION guard_credit_transfer_lot() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT','PRICED_TRANSFER') AND EXISTS(
      SELECT 1 FROM invoices WHERE enrollment_transfer_id=OLD.ref_id AND payment_method='TUITION_CREDIT') THEN
  RAISE EXCEPTION 'Credit transfer lot is immutable';
 END IF;
 IF TG_OP='UPDATE' AND NEW.ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT','PRICED_TRANSFER') AND EXISTS(
      SELECT 1 FROM invoices WHERE enrollment_transfer_id=NEW.ref_id AND payment_method='TUITION_CREDIT') THEN
  RAISE EXCEPTION 'Credit transfer lot is immutable';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_transfer_lot_immutable BEFORE UPDATE OR DELETE ON session_ledger
 FOR EACH ROW EXECUTE FUNCTION guard_credit_transfer_lot();
