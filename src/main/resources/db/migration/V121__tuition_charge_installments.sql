-- C8: append-only receipt allocations let one tuition charge be collected in several payments.
-- Legacy paid charges keep invoice_id; no historical allocation is inferred.
CREATE TABLE tuition_charge_allocations (
 id BIGSERIAL PRIMARY KEY,
 charge_id INTEGER NOT NULL REFERENCES tuition_charges(id),
 invoice_id INTEGER NOT NULL UNIQUE REFERENCES invoices(id),
 amount NUMERIC(18,2) NOT NULL CHECK (amount > 0),
 currency_code VARCHAR(3) NOT NULL,
 idempotency_key VARCHAR(100) NOT NULL CHECK (idempotency_key = btrim(idempotency_key) AND length(idempotency_key) BETWEEN 1 AND 100),
 request_hash VARCHAR(64) NOT NULL CHECK (request_hash ~ '^[0-9a-f]{64}$'),
 created_by INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(charge_id,idempotency_key)
);
CREATE INDEX idx_tuition_charge_allocations_charge ON tuition_charge_allocations(charge_id);

CREATE FUNCTION assert_tuition_charge_allocation(target_charge_id INTEGER) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE charge tuition_charges%ROWTYPE; allocated NUMERIC(18,2);
BEGIN
 SELECT * INTO charge FROM tuition_charges WHERE id=target_charge_id FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'Tuition installment charge does not exist'; END IF;
 SELECT COALESCE(SUM(a.amount),0) INTO allocated FROM tuition_charge_allocations a WHERE a.charge_id=charge.id;
 IF allocated>charge.total_amount THEN RAISE EXCEPTION 'Tuition installment allocations exceed charge total'; END IF;
 IF charge.status='PAID' AND allocated<>charge.total_amount THEN
  RAISE EXCEPTION 'Paid tuition installment charge must be fully allocated';
 END IF;
 IF EXISTS(
  SELECT 1 FROM tuition_charge_allocations a JOIN invoices i ON i.id=a.invoice_id
  WHERE a.charge_id=charge.id AND (
   a.currency_code<>charge.currency_code OR i.currency_code<>charge.currency_code
   OR i.amount<>a.amount OR i.registration_request_id IS DISTINCT FROM charge.registration_request_id
   OR i.partner_id IS DISTINCT FROM charge.partner_id OR i.status<>'CONFIRMED'
  )
 ) THEN RAISE EXCEPTION 'Tuition installment receipt does not match its charge'; END IF;
END $$;

CREATE FUNCTION check_tuition_charge_allocation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 PERFORM assert_tuition_charge_allocation(COALESCE(NEW.charge_id,OLD.charge_id));
 RETURN COALESCE(NEW,OLD);
END $$;
CREATE CONSTRAINT TRIGGER trg_tuition_charge_allocation_check AFTER INSERT OR UPDATE ON tuition_charge_allocations
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_tuition_charge_allocation();

CREATE FUNCTION check_installment_charge_update() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS(SELECT 1 FROM tuition_charge_allocations WHERE charge_id=NEW.id) THEN
  IF (NEW.registration_request_id,NEW.partner_id,NEW.student_id,NEW.total_amount,NEW.currency_code)
     IS DISTINCT FROM
     (OLD.registration_request_id,OLD.partner_id,OLD.student_id,OLD.total_amount,OLD.currency_code) THEN
   RAISE EXCEPTION 'Tuition installment charge principal and scope are immutable';
  END IF;
  PERFORM assert_tuition_charge_allocation(NEW.id);
 END IF;
 RETURN NEW;
END $$;
CREATE CONSTRAINT TRIGGER trg_installment_charge_check AFTER UPDATE ON tuition_charges
 DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION check_installment_charge_update();

CREATE FUNCTION guard_tuition_charge_allocation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Tuition installment allocation cannot be deleted'; END IF;
 IF NEW IS DISTINCT FROM OLD THEN RAISE EXCEPTION 'Tuition installment allocation is immutable'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_tuition_charge_allocation_immutable BEFORE UPDATE OR DELETE ON tuition_charge_allocations
 FOR EACH ROW EXECUTE FUNCTION guard_tuition_charge_allocation();

CREATE FUNCTION guard_installment_invoice() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS(SELECT 1 FROM tuition_charge_allocations WHERE invoice_id=OLD.id) THEN
  IF TG_OP='DELETE' THEN RAISE EXCEPTION 'Tuition installment receipt cannot be deleted'; END IF;
  IF (NEW.amount,NEW.currency_code,NEW.registration_request_id,NEW.partner_id,NEW.status,
      NEW.payment_method,NEW.payment_reference,NEW.custodian_node_id,NEW.confirmed_by)
     IS DISTINCT FROM
     (OLD.amount,OLD.currency_code,OLD.registration_request_id,OLD.partner_id,OLD.status,
      OLD.payment_method,OLD.payment_reference,OLD.custodian_node_id,OLD.confirmed_by) THEN
   RAISE EXCEPTION 'Tuition installment receipt evidence is immutable';
  END IF;
 END IF;
 IF TG_OP='DELETE' THEN RETURN OLD; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_installment_invoice_immutable BEFORE UPDATE OR DELETE ON invoices
 FOR EACH ROW EXECUTE FUNCTION guard_installment_invoice();

