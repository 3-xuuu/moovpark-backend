-- C8: append-only student credit can settle approved education-session top-ups.
-- No balances, historical receipts or approved prices are backfilled.
ALTER TABLE tuition_credit_ledger ADD COLUMN topup_request_id INTEGER REFERENCES moov_pass_topup_requests(id);
ALTER TABLE invoices ADD COLUMN tuition_credit_topup_id INTEGER UNIQUE REFERENCES moov_pass_topup_requests(id);
ALTER TABLE tuition_credit_ledger DROP CONSTRAINT ck_tuition_credit_kind;
ALTER TABLE tuition_credit_ledger ADD CONSTRAINT ck_tuition_credit_kind CHECK (
 (entry_type='TRANSFER_CREDIT' AND transfer_id IS NOT NULL AND exit_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND amount>0)
 OR (entry_type='EXIT_CREDIT' AND exit_id IS NOT NULL AND transfer_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND amount>0)
 OR (entry_type='CHARGE_APPLICATION' AND charge_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND point_migration_ledger_id IS NULL AND topup_request_id IS NULL AND amount<0)
 OR (entry_type='LEGACY_POINT_CREDIT' AND exit_id IS NOT NULL AND point_migration_ledger_id IS NOT NULL
  AND transfer_id IS NULL AND charge_id IS NULL AND credit_entry_id IS NULL AND topup_request_id IS NULL AND amount>0)
 OR (entry_type='TOPUP_APPLICATION' AND topup_request_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND charge_id IS NULL AND point_migration_ledger_id IS NULL AND amount<0));
CREATE UNIQUE INDEX uq_topup_credit_source ON tuition_credit_ledger(topup_request_id,credit_entry_id)
 WHERE topup_request_id IS NOT NULL;
ALTER TABLE invoices ADD CONSTRAINT ck_invoice_credit_topup CHECK (tuition_credit_topup_id IS NULL OR (
 moov_pass_key_id IS NOT NULL AND registration_request_id IS NULL AND tuition_credit_charge_id IS NULL
 AND tuition_credit_amount IS NULL AND tuition_credit_payment_hash IS NULL
 AND amount IS NOT NULL AND amount>0 AND status IS NOT NULL AND status='CONFIRMED'
 AND payment_method IS NOT NULL AND payment_method='TUITION_CREDIT' AND custodian_node_id IS NULL
 AND payment_provider IS NULL AND bank_info_snapshot IS NULL AND confirmed_by IS NOT NULL));

-- Share the same locked issuance budget across registration and top-up spending.
CREATE OR REPLACE FUNCTION check_tuition_credit_application() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE original tuition_credit_ledger%ROWTYPE; spent NUMERIC(18,2);
BEGIN
 IF NEW.entry_type IN ('CHARGE_APPLICATION','TOPUP_APPLICATION') THEN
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

-- Existing services only append. UPDATE/DELETE would bypass the INSERT budget guard.
CREATE FUNCTION guard_tuition_credit_append_only() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 RAISE EXCEPTION 'Tuition credit ledger is append-only';
END $$;
CREATE TRIGGER trg_tuition_credit_append_only BEFORE UPDATE OR DELETE ON tuition_credit_ledger
 FOR EACH ROW EXECUTE FUNCTION guard_tuition_credit_append_only();

CREATE FUNCTION assert_credit_topup_settlement(request_id INTEGER) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE request moov_pass_topup_requests%ROWTYPE; receipt invoices%ROWTYPE;
 funded NUMERIC(18,2); parts INTEGER; student_root INTEGER; seller_root INTEGER; purchases INTEGER;
BEGIN
 SELECT * INTO request FROM moov_pass_topup_requests WHERE id=request_id;
 SELECT * INTO receipt FROM invoices WHERE tuition_credit_topup_id=request_id;
 IF NOT FOUND THEN RAISE EXCEPTION 'Credit top-up requires its receipt'; END IF;
 IF request.id IS NULL OR request.status IS DISTINCT FROM 'PAID' OR request.paid_at IS NULL
    OR request.approved_sessions IS NULL OR request.approved_sessions<=0
    OR request.total_amount IS NULL OR request.total_amount<=0 OR request.currency_code IS NULL
    OR receipt.moov_pass_key_id IS DISTINCT FROM request.moov_pass_key_id
    OR receipt.partner_id IS DISTINCT FROM request.partner_id OR receipt.amount IS DISTINCT FROM request.total_amount THEN
  RAISE EXCEPTION 'Credit top-up receipt must match its paid approved request';
 END IF;
 SELECT root_tenant_id INTO student_root FROM students WHERE id=request.student_id;
 SELECT COALESCE(parent_id,id) INTO seller_root FROM partners WHERE id=request.partner_id;
 IF student_root IS NULL OR seller_root IS DISTINCT FROM student_root OR NOT EXISTS(SELECT 1 FROM moov_pass_keys k
      WHERE k.id=request.moov_pass_key_id AND k.student_id=request.student_id AND k.pass_type=3) THEN
  RAISE EXCEPTION 'Credit top-up must retain its student and session card';
 END IF;
 SELECT COALESCE(-SUM(amount),0),COUNT(*) INTO funded,parts FROM tuition_credit_ledger WHERE topup_request_id=request_id;
 IF parts=0 OR funded<>request.total_amount OR EXISTS(SELECT 1 FROM tuition_credit_ledger c WHERE c.topup_request_id=request_id
    AND (c.entry_type<>'TOPUP_APPLICATION' OR c.student_id<>request.student_id OR c.root_tenant_id<>student_root
         OR c.currency_code<>request.currency_code OR c.amount>=0)) THEN
  RAISE EXCEPTION 'Credit top-up must be funded by matching credit applications';
 END IF;
 SELECT COUNT(*) INTO purchases FROM session_ledger WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=request_id;
 IF purchases<>1 OR NOT EXISTS(SELECT 1 FROM session_ledger s WHERE s.ref_type='TOPUP_TUITION_CREDIT'
    AND s.ref_id=request_id AND s.entry_type='PURCHASE' AND s.moov_pass_key_id=request.moov_pass_key_id
    AND s.student_id=request.student_id AND s.quantity=request.approved_sessions
    AND s.lot_amount=request.total_amount AND s.lot_currency=request.currency_code) THEN
  RAISE EXCEPTION 'Credit top-up must have exactly its approved priced purchase lot';
 END IF;
 IF request.currency_code IN ('VND','IDR','JPY','KRW','ISK','XOF','XAF','GNF','CLP','PYG')
    AND request.total_amount<>trunc(request.total_amount) THEN
  RAISE EXCEPTION 'Credit top-up amount must use the currency minor unit';
 END IF;
 IF EXISTS(SELECT 1 FROM tuition_payment_intents WHERE source_type='MOOVPASS_TOPUP' AND source_ref_id=request_id)
    OR EXISTS(SELECT 1 FROM manual_payment_proofs WHERE source_type='MOOVPASS_TOPUP' AND source_ref_id=request_id) THEN
  RAISE EXCEPTION 'Credit top-up external payment history requires reconciliation';
 END IF;
END $$;

CREATE FUNCTION check_credit_topup_settlement() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE request_id INTEGER;
BEGIN
 IF TG_TABLE_NAME='invoices' THEN request_id=NEW.tuition_credit_topup_id;
 ELSIF TG_TABLE_NAME='tuition_credit_ledger' THEN request_id=NEW.topup_request_id;
 ELSIF TG_TABLE_NAME='session_ledger' THEN
  IF NEW.ref_type='TOPUP_TUITION_CREDIT' THEN request_id=NEW.ref_id; END IF;
 ELSE
  IF EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_topup_id=NEW.id) THEN request_id=NEW.id; END IF;
 END IF;
 IF request_id IS NOT NULL THEN PERFORM assert_credit_topup_settlement(request_id); END IF;
 RETURN NEW;
END $$;
CREATE CONSTRAINT TRIGGER trg_credit_topup_receipt AFTER INSERT OR UPDATE ON invoices
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_topup_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_topup_application AFTER INSERT ON tuition_credit_ledger
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_topup_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_topup_purchase AFTER INSERT ON session_ledger
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_topup_settlement();
CREATE CONSTRAINT TRIGGER trg_credit_topup_paid AFTER UPDATE ON moov_pass_topup_requests
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_credit_topup_settlement();

CREATE FUNCTION guard_credit_topup_receipt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.tuition_credit_topup_id IS NOT NULL THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Credit top-up receipt cannot be deleted'; END IF;
  IF (NEW.tuition_credit_topup_id,NEW.moov_pass_key_id,NEW.registration_request_id,NEW.partner_id,NEW.amount,
      NEW.payment_method,NEW.status,NEW.custodian_node_id,NEW.confirmed_by)
     IS DISTINCT FROM
     (OLD.tuition_credit_topup_id,OLD.moov_pass_key_id,OLD.registration_request_id,OLD.partner_id,OLD.amount,
      OLD.payment_method,OLD.status,OLD.custodian_node_id,OLD.confirmed_by) THEN
   RAISE EXCEPTION 'Credit top-up receipt is immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_topup_receipt_immutable BEFORE UPDATE OR DELETE ON invoices
 FOR EACH ROW EXECUTE FUNCTION guard_credit_topup_receipt();

CREATE FUNCTION guard_credit_topup_request() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_topup_id=OLD.id) THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Credit top-up request cannot be deleted'; END IF;
  IF (NEW.id,NEW.moov_pass_key_id,NEW.student_id,NEW.partner_id,NEW.approved_sessions,NEW.total_amount,NEW.currency_code)
     IS DISTINCT FROM
     (OLD.id,OLD.moov_pass_key_id,OLD.student_id,OLD.partner_id,OLD.approved_sessions,OLD.total_amount,OLD.currency_code)
     OR NEW.status IS DISTINCT FROM 'PAID' OR NEW.paid_at IS NULL
     OR OLD.status='PAID' AND NEW.paid_at IS DISTINCT FROM OLD.paid_at THEN
   RAISE EXCEPTION 'Credit top-up approval and settlement are immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_topup_request_immutable BEFORE UPDATE OR DELETE ON moov_pass_topup_requests
 FOR EACH ROW EXECUTE FUNCTION guard_credit_topup_request();

CREATE FUNCTION guard_credit_topup_purchase() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.ref_type='TOPUP_TUITION_CREDIT' THEN RAISE EXCEPTION 'Credit top-up purchase lot is immutable'; END IF;
 IF TG_OP='UPDATE' AND NEW.ref_type='TOPUP_TUITION_CREDIT' THEN RAISE EXCEPTION 'Credit top-up purchase lot is immutable'; END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_topup_purchase_immutable BEFORE UPDATE OR DELETE ON session_ledger
 FOR EACH ROW EXECUTE FUNCTION guard_credit_topup_purchase();

-- Lock the shared request BEFORE an external record is inserted. The credit writer
-- then either sees its history or commits PAID before this external writer proceeds.
CREATE FUNCTION guard_credit_topup_external_writer() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.source_type='MOOVPASS_TOPUP' THEN
  PERFORM 1 FROM moov_pass_topup_requests WHERE id=NEW.source_ref_id FOR UPDATE;
  IF EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_topup_id=NEW.source_ref_id) THEN
   RAISE EXCEPTION 'Credit top-up is already settled; do not create an external payment';
  END IF;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_credit_topup_intent_writer BEFORE INSERT OR UPDATE ON tuition_payment_intents
 FOR EACH ROW EXECUTE FUNCTION guard_credit_topup_external_writer();
CREATE TRIGGER trg_credit_topup_proof_writer BEFORE INSERT OR UPDATE ON manual_payment_proofs
 FOR EACH ROW EXECUTE FUNCTION guard_credit_topup_external_writer();
