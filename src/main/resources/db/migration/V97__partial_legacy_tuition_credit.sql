-- Expand only. V96 receipts and ordinary exit credits retain their meaning.
-- Applications can roll back to V96 while this schema and its issued credit rows remain.
ALTER TABLE tuition_credit_ledger ADD COLUMN point_migration_ledger_id INTEGER UNIQUE REFERENCES point_ledger(id);
ALTER TABLE tuition_credit_ledger DROP CONSTRAINT ck_tuition_credit_kind;
ALTER TABLE tuition_credit_ledger ADD CONSTRAINT ck_tuition_credit_kind CHECK (
 (entry_type='TRANSFER_CREDIT' AND transfer_id IS NOT NULL AND exit_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND amount>0)
 OR (entry_type='EXIT_CREDIT' AND exit_id IS NOT NULL AND transfer_id IS NULL AND charge_id IS NULL
  AND credit_entry_id IS NULL AND point_migration_ledger_id IS NULL AND amount>0)
 OR (entry_type='CHARGE_APPLICATION' AND charge_id IS NOT NULL AND credit_entry_id IS NOT NULL
  AND transfer_id IS NULL AND exit_id IS NULL AND point_migration_ledger_id IS NULL AND amount<0)
 OR (entry_type='LEGACY_POINT_CREDIT' AND exit_id IS NOT NULL AND point_migration_ledger_id IS NOT NULL
  AND transfer_id IS NULL AND charge_id IS NULL AND credit_entry_id IS NULL AND amount>0));
DROP INDEX uq_exit_credit_source;
CREATE UNIQUE INDEX uq_exit_credit_source ON tuition_credit_ledger(exit_id,source_revenue_id) WHERE entry_type='EXIT_CREDIT';

CREATE TABLE legacy_tuition_credit_conversions (
 point_ledger_id INTEGER PRIMARY KEY REFERENCES point_ledger(id),
 topup_id INTEGER NOT NULL REFERENCES point_topups(id),
 exit_id INTEGER NOT NULL REFERENCES enrollment_exits(id),
 revenue_ledger_id INTEGER NOT NULL UNIQUE REFERENCES revenue_ledger(id),
 credit_entry_id INTEGER NOT NULL UNIQUE REFERENCES tuition_credit_ledger(id),
 points INTEGER NOT NULL CHECK(points>0),
 amount NUMERIC(18,2) NOT NULL CHECK(amount>0),
 currency_code VARCHAR(3) NOT NULL,
 quote_hash VARCHAR(64) NOT NULL CHECK(quote_hash ~ '^[a-f0-9]{64}$'),
 actor_user_id INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(topup_id,quote_hash)
);

CREATE FUNCTION check_partial_legacy_tuition_credit() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE original revenue_ledger%ROWTYPE; topup point_topups%ROWTYPE;
 prior_points BIGINT; prior_amount NUMERIC; money_scale INTEGER;
BEGIN
 SELECT r.* INTO original FROM revenue_ledger r
  JOIN tuition_credit_ledger c ON c.source_revenue_id=r.id WHERE c.id=NEW.credit_entry_id FOR UPDATE OF r;
 IF NOT FOUND THEN RAISE EXCEPTION 'Missing partial credit funding'; END IF;
 SELECT * INTO STRICT topup FROM point_topups WHERE id=NEW.topup_id;
 IF EXISTS(SELECT 1 FROM legacy_tuition_credit_migrations WHERE topup_id=NEW.topup_id) THEN
  RAISE EXCEPTION 'Legacy credit already fully migrated by V96';
 END IF;
 SELECT COALESCE(SUM(points),0),COALESCE(SUM(amount),0) INTO prior_points,prior_amount
  FROM legacy_tuition_credit_conversions WHERE topup_id=NEW.topup_id;
 money_scale:=CASE WHEN topup.currency_code IN ('VND','IDR','JPY','KRW','ISK','XOF','XAF','GNF','CLP','PYG') THEN 0 ELSE 2 END;
 IF prior_points+NEW.points>topup.paid_points
  OR prior_amount+NEW.amount<>trunc(topup.amount*(prior_points+NEW.points)/topup.paid_points,money_scale) THEN
  RAISE EXCEPTION 'Partial credit exceeds its original point or money entitlement';
 END IF;
 IF NOT EXISTS (
  SELECT 1 FROM enrollment_exits x
  JOIN students s ON s.id=x.student_id AND s.root_tenant_id=topup.root_partner_id
  JOIN point_ledger p ON p.id=NEW.point_ledger_id AND p.wallet_id=topup.wallet_id
  JOIN revenue_ledger r ON r.id=NEW.revenue_ledger_id
  JOIN tuition_credit_ledger c ON c.id=NEW.credit_entry_id AND c.exit_id=x.id
  WHERE x.id=NEW.exit_id AND x.point_topup_id=topup.id AND x.outcome='WALLET_CREDIT' AND x.amount_returned=topup.amount
   AND topup.channel='CREDIT' AND topup.status='PAID' AND topup.bonus_points=0 AND topup.currency_code=NEW.currency_code
   AND original.source_type='POINT_TOPUP' AND original.source_ref_id=topup.id AND original.gross_amount=topup.amount
   AND original.complex_id=topup.root_partner_id AND original.zone_id IS NULL AND original.custodian_node_id=topup.root_partner_id
   AND p.entry_type='CREDIT_MIGRATION' AND p.ref_id=topup.id AND p.paid_delta=-NEW.points AND p.bonus_delta=0
   AND p.actor_user_id=NEW.actor_user_id
   AND r.source_type='POINT_CREDIT_MIGRATION' AND r.source_ref_id=topup.id AND r.reverses_entry_id=original.id
   AND r.gross_amount=-NEW.amount AND r.complex_net=-NEW.amount AND r.zone_net=0
   AND r.complex_id=original.complex_id AND r.zone_id IS NULL AND r.custodian_node_id=original.custodian_node_id
   AND c.entry_type='LEGACY_POINT_CREDIT' AND c.point_migration_ledger_id=p.id
   AND c.student_id=x.student_id AND c.root_tenant_id=topup.root_partner_id AND c.amount=NEW.amount
   AND c.currency_code=NEW.currency_code AND c.custodian_node_id=original.custodian_node_id AND c.actor_user_id=NEW.actor_user_id
 ) THEN RAISE EXCEPTION 'Partial credit must retain its point debit, student, currency and funding'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_partial_legacy_tuition_credit BEFORE INSERT ON legacy_tuition_credit_conversions
 FOR EACH ROW EXECUTE FUNCTION check_partial_legacy_tuition_credit();
