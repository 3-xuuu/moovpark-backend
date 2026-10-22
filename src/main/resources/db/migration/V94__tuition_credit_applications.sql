-- C8: tuition-only money, independent of points and their denomination/program settings.
ALTER TABLE tuition_credit_ledger ALTER COLUMN transfer_id DROP NOT NULL;
ALTER TABLE tuition_credit_ledger ADD COLUMN exit_id INTEGER REFERENCES enrollment_exits(id),
 ADD COLUMN charge_id INTEGER REFERENCES tuition_charges(id),
 ADD COLUMN credit_entry_id INTEGER REFERENCES tuition_credit_ledger(id);
ALTER TABLE tuition_credit_ledger DROP CONSTRAINT tuition_credit_ledger_entry_type_check;
ALTER TABLE tuition_credit_ledger DROP CONSTRAINT tuition_credit_ledger_amount_check;
ALTER TABLE tuition_credit_ledger ADD CONSTRAINT ck_tuition_credit_kind CHECK (
 (entry_type='TRANSFER_CREDIT' AND transfer_id IS NOT NULL AND exit_id IS NULL AND charge_id IS NULL AND credit_entry_id IS NULL AND amount>0)
 OR (entry_type='EXIT_CREDIT' AND exit_id IS NOT NULL AND transfer_id IS NULL AND charge_id IS NULL AND credit_entry_id IS NULL AND amount>0)
 OR (entry_type='CHARGE_APPLICATION' AND charge_id IS NOT NULL AND credit_entry_id IS NOT NULL AND transfer_id IS NULL AND exit_id IS NULL AND amount<0));
CREATE UNIQUE INDEX uq_exit_credit_source ON tuition_credit_ledger(exit_id,source_revenue_id) WHERE exit_id IS NOT NULL;
CREATE UNIQUE INDEX uq_charge_credit_source ON tuition_credit_ledger(charge_id,credit_entry_id) WHERE charge_id IS NOT NULL;
CREATE TABLE tuition_credit_accounts (
 student_id INTEGER PRIMARY KEY REFERENCES students(id),
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id)
);
ALTER TABLE invoices ADD COLUMN tuition_credit_charge_id INTEGER UNIQUE REFERENCES tuition_charges(id);
ALTER TABLE enrollment_exits DROP CONSTRAINT ck_enrollment_exits_outcome;
ALTER TABLE enrollment_exits ADD CONSTRAINT ck_enrollment_exits_outcome
 CHECK(outcome IN ('NO_REFUND','WALLET_CREDIT','TUITION_CREDIT','REFUNDED_OUTSIDE'));

-- Do not blindly copy legacy CREDIT topups: part of their paid-point lot may already
-- have been spent, refunded, or voided. Historical rows require reconciliation.

-- Enforce currency/tenant/source conservation even if another writer bypasses the service.
CREATE FUNCTION check_tuition_credit_application() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE original tuition_credit_ledger%ROWTYPE; spent NUMERIC(18,2);
BEGIN
 IF NEW.entry_type='CHARGE_APPLICATION' THEN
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
CREATE TRIGGER trg_tuition_credit_application BEFORE INSERT ON tuition_credit_ledger
 FOR EACH ROW EXECUTE FUNCTION check_tuition_credit_application();
