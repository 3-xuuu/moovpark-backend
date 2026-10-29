-- Hold tuition credit while a gateway collects the positive remainder.
CREATE TABLE tuition_credit_holds (
 intent_id BIGINT PRIMARY KEY REFERENCES tuition_payment_intents(id),
 charge_id INTEGER NOT NULL REFERENCES tuition_charges(id),
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 student_id INTEGER NOT NULL REFERENCES students(id),
 currency_code VARCHAR(3) NOT NULL CHECK(currency_code ~ '^[A-Z]{3}$'),
 amount NUMERIC(18,2) NOT NULL CHECK(amount>0),
 request_hash VARCHAR(64) NOT NULL CHECK(request_hash ~ '^[a-f0-9]{64}$'),
 status VARCHAR(16) NOT NULL CHECK(status IN ('ACTIVE','CONSUMED','RELEASED')),
 expires_at TIMESTAMP NOT NULL,
 actor_user_id INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 settled_at TIMESTAMP
);

CREATE TABLE tuition_credit_hold_parts (
 intent_id BIGINT NOT NULL REFERENCES tuition_credit_holds(intent_id),
 credit_entry_id INTEGER NOT NULL REFERENCES tuition_credit_ledger(id),
 amount NUMERIC(18,2) NOT NULL CHECK(amount>0),
 PRIMARY KEY(intent_id,credit_entry_id)
);

CREATE INDEX ix_tuition_credit_holds_active_expiry ON tuition_credit_holds(expires_at)
 WHERE status='ACTIVE';
CREATE INDEX ix_tuition_credit_hold_parts_credit ON tuition_credit_hold_parts(credit_entry_id);

CREATE FUNCTION check_tuition_credit_hold() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE intent tuition_payment_intents%ROWTYPE; charge tuition_charges%ROWTYPE; student_root INTEGER;
BEGIN
 SELECT * INTO STRICT intent FROM tuition_payment_intents WHERE id=NEW.intent_id;
 SELECT * INTO STRICT charge FROM tuition_charges WHERE id=NEW.charge_id;
 IF intent.source_type<>'TUITION_CHARGE' OR intent.source_ref_id<>charge.id
   OR intent.status<>'PENDING' OR intent.amount+NEW.amount<>charge.total_amount
   OR intent.currency_code<>NEW.currency_code OR charge.currency_code<>NEW.currency_code
   OR charge.student_id<>NEW.student_id OR charge.status<>'DUE'
   OR intent.expires_at IS DISTINCT FROM NEW.expires_at THEN
  RAISE EXCEPTION 'Tuition credit hold does not match its pending intent and charge';
 END IF;
 SELECT s.root_tenant_id INTO STRICT student_root FROM students s WHERE s.id=NEW.student_id;
 IF student_root<>NEW.root_tenant_id THEN
  RAISE EXCEPTION 'Tuition credit hold does not match the student tenant';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_tuition_credit_hold_header BEFORE INSERT ON tuition_credit_holds
 FOR EACH ROW EXECUTE FUNCTION check_tuition_credit_hold();

CREATE FUNCTION keep_tuition_credit_hold_identity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF OLD.intent_id<>NEW.intent_id OR OLD.charge_id<>NEW.charge_id
   OR OLD.root_tenant_id<>NEW.root_tenant_id OR OLD.student_id<>NEW.student_id
   OR OLD.currency_code<>NEW.currency_code OR OLD.amount<>NEW.amount
   OR OLD.request_hash<>NEW.request_hash OR OLD.expires_at<>NEW.expires_at
   OR OLD.actor_user_id<>NEW.actor_user_id OR OLD.created_at<>NEW.created_at
   OR OLD.status<>'ACTIVE' OR NEW.status NOT IN ('CONSUMED','RELEASED')
   OR NEW.settled_at IS NULL THEN
  RAISE EXCEPTION 'Tuition credit hold is immutable outside its terminal transition';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_tuition_credit_hold_update BEFORE UPDATE ON tuition_credit_holds
 FOR EACH ROW EXECUTE FUNCTION keep_tuition_credit_hold_identity();
CREATE FUNCTION keep_tuition_credit_hold_immutable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 RAISE EXCEPTION 'Tuition credit hold is immutable';
END $$;
CREATE TRIGGER trg_tuition_credit_hold_delete BEFORE DELETE ON tuition_credit_holds
 FOR EACH ROW EXECUTE FUNCTION keep_tuition_credit_hold_immutable();
CREATE TRIGGER trg_tuition_credit_hold_parts_immutable BEFORE UPDATE OR DELETE ON tuition_credit_hold_parts
 FOR EACH ROW EXECUTE FUNCTION keep_tuition_credit_hold_immutable();

CREATE FUNCTION check_tuition_credit_hold_parts() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE hold tuition_credit_holds%ROWTYPE; part RECORD; parts_total NUMERIC(18,2); used NUMERIC(18,2); held NUMERIC(18,2);
BEGIN
 SELECT * INTO STRICT hold FROM tuition_credit_holds WHERE intent_id=NEW.intent_id;
 SELECT COALESCE(SUM(amount),0) INTO parts_total FROM tuition_credit_hold_parts WHERE intent_id=hold.intent_id;
 IF parts_total<>hold.amount THEN RAISE EXCEPTION 'Tuition credit hold parts must equal the hold amount'; END IF;
 FOR part IN SELECT p.credit_entry_id,p.amount AS part_amount,c.amount AS issuance_amount,
   c.root_tenant_id,c.student_id,c.currency_code
   FROM tuition_credit_hold_parts p JOIN tuition_credit_ledger c ON c.id=p.credit_entry_id
   WHERE p.intent_id=hold.intent_id LOOP
  PERFORM 1 FROM tuition_credit_ledger WHERE id=part.credit_entry_id FOR UPDATE;
  IF part.part_amount<=0 OR part.issuance_amount<=0 OR part.root_tenant_id<>hold.root_tenant_id
    OR part.student_id<>hold.student_id OR part.currency_code<>hold.currency_code THEN
   RAISE EXCEPTION 'Tuition credit hold part must reference matching positive issuance';
  END IF;
  SELECT COALESCE(-SUM(amount),0) INTO used FROM tuition_credit_ledger WHERE credit_entry_id=part.credit_entry_id;
  SELECT COALESCE(SUM(p.amount),0) INTO held FROM tuition_credit_hold_parts p
   JOIN tuition_credit_holds h ON h.intent_id=p.intent_id
   WHERE p.credit_entry_id=part.credit_entry_id AND h.status='ACTIVE';
  IF used+held>part.issuance_amount THEN RAISE EXCEPTION 'Tuition credit issuance over-held'; END IF;
 END LOOP;
 RETURN NULL;
END $$;
CREATE CONSTRAINT TRIGGER trg_tuition_credit_hold_parts_check
 AFTER INSERT ON tuition_credit_hold_parts DEFERRABLE INITIALLY DEFERRED
 FOR EACH ROW EXECUTE FUNCTION check_tuition_credit_hold_parts();
CREATE CONSTRAINT TRIGGER trg_tuition_credit_hold_header_check
 AFTER INSERT ON tuition_credit_holds DEFERRABLE INITIALLY DEFERRED
 FOR EACH ROW EXECUTE FUNCTION check_tuition_credit_hold_parts();
