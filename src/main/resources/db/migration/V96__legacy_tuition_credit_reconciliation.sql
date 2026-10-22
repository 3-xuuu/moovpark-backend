-- V95 is reserved for the separate Talent Wallet change.
-- No automatic historical copy: only the reviewed service may convert an evidenced balance.
ALTER TABLE point_ledger DROP CONSTRAINT IF EXISTS ck_point_ledger_entry_type;
ALTER TABLE point_ledger ADD CONSTRAINT ck_point_ledger_entry_type CHECK(entry_type IN (
 'TOPUP','BONUS_GRANT','REDEEM','REDEEM_VOID','REFUND','BONUS_EXPIRE','ADJUST','TOPUP_VOID','STAFF_GRANT','CREDIT_MIGRATION'));
ALTER TABLE revenue_ledger DROP CONSTRAINT revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger ADD CONSTRAINT revenue_ledger_source_type_check CHECK(source_type IN (
 'REGISTRATION_FEE','MOOVPASS_STANDALONE','MOOVPASS_TOPUP','REGISTRATION_REVERSAL',
 'GUEST_ORDER','EVENT_TICKET','EVENT_TICKET_REVERSAL','POINT_REDEMPTION','POINT_REDEMPTION_REVERSAL',
 'POINT_TOPUP','POINT_TOPUP_VOID','POINT_REFUND','POINT_SPEND_OFFSET','POINT_SPEND_OFFSET_REVERSAL',
 'ENROLLMENT_REFUND','ENROLLMENT_TRANSFER_OUT','ENROLLMENT_TRANSFER_IN','POINT_CREDIT_MIGRATION'));

CREATE INDEX ix_legacy_credit_topups ON point_topups(root_partner_id,id) WHERE channel='CREDIT';

CREATE TABLE legacy_tuition_credit_migrations (
 topup_id INTEGER PRIMARY KEY REFERENCES point_topups(id),
 exit_id INTEGER NOT NULL UNIQUE REFERENCES enrollment_exits(id),
 point_ledger_id INTEGER NOT NULL UNIQUE REFERENCES point_ledger(id),
 revenue_ledger_id INTEGER NOT NULL UNIQUE REFERENCES revenue_ledger(id),
 credit_entry_id INTEGER NOT NULL UNIQUE REFERENCES tuition_credit_ledger(id),
 points INTEGER NOT NULL CHECK(points > 0),
 amount NUMERIC(18,2) NOT NULL CHECK(amount > 0),
 currency_code VARCHAR(3) NOT NULL,
 actor_user_id INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- The receipt must join the exact debit, revenue disposition and student credit.
CREATE FUNCTION check_legacy_tuition_credit_migration() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NOT EXISTS (
  SELECT 1 FROM point_topups t
  JOIN enrollment_exits x ON x.id=NEW.exit_id AND x.point_topup_id=t.id
  JOIN students s ON s.id=x.student_id AND s.root_tenant_id=t.root_partner_id
  JOIN point_ledger p ON p.id=NEW.point_ledger_id AND p.wallet_id=t.wallet_id
  JOIN revenue_ledger r ON r.id=NEW.revenue_ledger_id
  JOIN tuition_credit_ledger c ON c.id=NEW.credit_entry_id AND c.exit_id=x.id
  JOIN revenue_ledger original ON original.id=c.source_revenue_id
  WHERE t.id=NEW.topup_id AND t.channel='CREDIT' AND t.status='PAID' AND t.bonus_points=0
   AND t.paid_points=NEW.points AND t.amount=NEW.amount AND t.currency_code=NEW.currency_code
   AND x.outcome='WALLET_CREDIT' AND x.amount_returned=NEW.amount
   AND p.entry_type='CREDIT_MIGRATION' AND p.ref_id=t.id AND p.paid_delta=-NEW.points AND p.bonus_delta=0
   AND r.source_type='POINT_CREDIT_MIGRATION' AND r.source_ref_id=t.id AND r.reverses_entry_id=original.id
   AND r.gross_amount=-NEW.amount AND r.complex_net=-NEW.amount AND r.zone_net=0
   AND original.source_type='POINT_TOPUP' AND original.source_ref_id=t.id AND original.gross_amount=NEW.amount
   AND original.complex_id=t.root_partner_id AND original.zone_id IS NULL
   AND original.custodian_node_id=t.root_partner_id
   AND r.complex_id=original.complex_id AND r.zone_id IS NULL AND r.custodian_node_id=original.custodian_node_id
   AND c.entry_type='EXIT_CREDIT' AND c.student_id=x.student_id AND c.root_tenant_id=t.root_partner_id
   AND c.amount=NEW.amount AND c.currency_code=NEW.currency_code AND c.custodian_node_id=original.custodian_node_id
   AND p.actor_user_id=NEW.actor_user_id AND c.actor_user_id=NEW.actor_user_id
 ) THEN
  RAISE EXCEPTION 'Legacy tuition credit migration must conserve its evidenced points, money and student account';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_legacy_tuition_credit_migration BEFORE INSERT ON legacy_tuition_credit_migrations
 FOR EACH ROW EXECUTE FUNCTION check_legacy_tuition_credit_migration();
