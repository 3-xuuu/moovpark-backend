-- C8: nullable snapshots preserve V94 receipts; no historical money or credits are rewritten.
ALTER TABLE invoices ADD COLUMN tuition_credit_amount NUMERIC(18,2),
 ADD COLUMN tuition_credit_payment_hash VARCHAR(64);
ALTER TABLE invoices ADD CONSTRAINT ck_invoice_mixed_tuition_credit CHECK (
 (tuition_credit_amount IS NULL AND tuition_credit_payment_hash IS NULL)
 OR (tuition_credit_amount IS NOT NULL AND tuition_credit_payment_hash IS NOT NULL
     AND tuition_credit_payment_hash ~ '^[0-9a-f]{64}$'
     AND tuition_credit_charge_id IS NOT NULL AND registration_request_id IS NOT NULL
     AND amount IS NOT NULL AND tuition_credit_amount>0 AND tuition_credit_amount<amount
     AND payment_method IS NOT NULL AND payment_method IN ('CASH','BANK_TRANSFER')
     AND status IS NOT NULL AND status='CONFIRMED' AND payment_provider IS NULL
     AND custodian_node_id IS NOT NULL AND confirmed_by IS NOT NULL
     AND (payment_method='CASH' AND bank_info_snapshot IS NULL
          OR payment_method='BANK_TRANSFER' AND bank_info_snapshot IS NOT NULL
             AND payment_reference IS NOT NULL AND payment_reference=btrim(payment_reference)
             AND length(payment_reference) BETWEEN 1 AND 200)));
CREATE UNIQUE INDEX uq_mixed_tuition_bank_reference ON invoices(custodian_node_id,payment_reference)
 WHERE tuition_credit_payment_hash IS NOT NULL AND payment_method='BANK_TRANSFER';

CREATE FUNCTION assert_mixed_tuition_receipt(receipt_id INTEGER) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE receipt invoices%ROWTYPE; charge tuition_charges%ROWTYPE;
 funded NUMERIC(18,2); portions INTEGER; student_root INTEGER; collector_root INTEGER;
BEGIN
 SELECT * INTO receipt FROM invoices WHERE id=receipt_id;
 IF NOT FOUND OR receipt.tuition_credit_payment_hash IS NULL THEN RETURN; END IF;
 SELECT * INTO charge FROM tuition_charges WHERE id=receipt.tuition_credit_charge_id;
 IF NOT FOUND OR charge.registration_request_id IS DISTINCT FROM receipt.registration_request_id
    OR charge.partner_id IS DISTINCT FROM receipt.partner_id
    OR charge.total_amount IS DISTINCT FROM receipt.amount
    OR charge.status IS DISTINCT FROM 'PAID' OR charge.invoice_id IS DISTINCT FROM receipt.id THEN
  RAISE EXCEPTION 'Mixed tuition receipt must match its paid charge';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM registration_requests r WHERE r.id=charge.registration_request_id
               AND r.student_id=charge.student_id AND r.class_id=charge.class_id AND r.partner_id=charge.partner_id) THEN
  RAISE EXCEPTION 'Mixed tuition charge must match its registration';
 END IF;
 SELECT root_tenant_id INTO student_root FROM students WHERE id=charge.student_id;
 SELECT COALESCE(parent_id,id) INTO collector_root FROM partners WHERE id=receipt.custodian_node_id;
 IF student_root IS NULL OR collector_root IS DISTINCT FROM student_root THEN
  RAISE EXCEPTION 'Mixed tuition collector must belong to the student tenant';
 END IF;
 SELECT COALESCE(-SUM(amount),0),COUNT(*) INTO funded,portions
 FROM tuition_credit_ledger WHERE charge_id=charge.id;
 IF portions=0 OR funded<>receipt.tuition_credit_amount OR EXISTS (
   SELECT 1 FROM tuition_credit_ledger c WHERE c.charge_id=charge.id AND
    (c.entry_type<>'CHARGE_APPLICATION' OR c.amount>=0 OR c.student_id<>charge.student_id
     OR c.root_tenant_id<>student_root OR c.currency_code<>charge.currency_code)) THEN
  RAISE EXCEPTION 'Mixed tuition receipt credit does not match its applications';
 END IF;
 -- Same zero-decimal currencies as CurrencyResolver.minorUnitsPerMajor.
 IF charge.currency_code IN ('VND','IDR','JPY','KRW','ISK','XOF','XAF','GNF','CLP','PYG')
    AND (receipt.amount<>trunc(receipt.amount) OR funded<>trunc(funded)) THEN
  RAISE EXCEPTION 'Mixed tuition amount must use the currency minor unit';
 END IF;
END $$;

CREATE FUNCTION check_mixed_tuition_receipt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 PERFORM assert_mixed_tuition_receipt(NEW.id);
 RETURN NEW;
END $$;
CREATE CONSTRAINT TRIGGER trg_mixed_tuition_receipt AFTER INSERT OR UPDATE ON invoices
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_mixed_tuition_receipt();

CREATE FUNCTION guard_mixed_tuition_receipt() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.tuition_credit_payment_hash IS NOT NULL THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Mixed tuition receipt cannot be deleted'; END IF;
  IF (NEW.amount,NEW.tuition_credit_amount,NEW.tuition_credit_payment_hash,NEW.tuition_credit_charge_id,
      NEW.registration_request_id,NEW.partner_id,NEW.custodian_node_id,NEW.payment_method,
      NEW.payment_reference,NEW.bank_info_snapshot,NEW.confirmed_by,NEW.status,NEW.payment_provider)
     IS DISTINCT FROM
     (OLD.amount,OLD.tuition_credit_amount,OLD.tuition_credit_payment_hash,OLD.tuition_credit_charge_id,
      OLD.registration_request_id,OLD.partner_id,OLD.custodian_node_id,OLD.payment_method,
      OLD.payment_reference,OLD.bank_info_snapshot,OLD.confirmed_by,OLD.status,OLD.payment_provider) THEN
   RAISE EXCEPTION 'Mixed tuition settlement evidence is immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_mixed_tuition_receipt_immutable BEFORE UPDATE OR DELETE ON invoices
 FOR EACH ROW EXECUTE FUNCTION guard_mixed_tuition_receipt();

CREATE FUNCTION guard_mixed_tuition_application() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='UPDATE' AND EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_charge_id=NEW.charge_id
                             AND tuition_credit_payment_hash IS NOT NULL) THEN
  RAISE EXCEPTION 'Mixed tuition applications are immutable';
 END IF;
 IF EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_charge_id=OLD.charge_id
           AND tuition_credit_payment_hash IS NOT NULL)
    OR EXISTS(SELECT 1 FROM tuition_credit_ledger a JOIN invoices i ON i.tuition_credit_charge_id=a.charge_id
              WHERE a.credit_entry_id=OLD.id AND i.tuition_credit_payment_hash IS NOT NULL) THEN
  RAISE EXCEPTION 'Mixed tuition applications are immutable';
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_mixed_tuition_application_immutable BEFORE UPDATE OR DELETE ON tuition_credit_ledger
 FOR EACH ROW EXECUTE FUNCTION guard_mixed_tuition_application();

CREATE FUNCTION check_mixed_tuition_application() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE receipt_id INTEGER;
BEGIN
 FOR receipt_id IN SELECT id FROM invoices WHERE tuition_credit_charge_id=NEW.charge_id
                   AND tuition_credit_payment_hash IS NOT NULL LOOP
  PERFORM assert_mixed_tuition_receipt(receipt_id);
 END LOOP;
 RETURN NEW;
END $$;
CREATE CONSTRAINT TRIGGER trg_mixed_tuition_application AFTER INSERT ON tuition_credit_ledger
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_mixed_tuition_application();

CREATE FUNCTION guard_mixed_tuition_charge() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.status='PAID' AND EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_charge_id=OLD.id
                               AND tuition_credit_payment_hash IS NOT NULL) THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Mixed tuition charge cannot be deleted'; END IF;
  IF (NEW.status,NEW.invoice_id,NEW.student_id,NEW.class_id,NEW.registration_request_id,NEW.partner_id,
      NEW.total_amount,NEW.currency_code) IS DISTINCT FROM
     (OLD.status,OLD.invoice_id,OLD.student_id,OLD.class_id,OLD.registration_request_id,OLD.partner_id,
      OLD.total_amount,OLD.currency_code) THEN
   RAISE EXCEPTION 'Mixed tuition charge settlement is immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_mixed_tuition_charge_immutable BEFORE UPDATE OR DELETE ON tuition_charges
 FOR EACH ROW EXECUTE FUNCTION guard_mixed_tuition_charge();
