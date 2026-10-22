-- Preserve paid entitlement even when a tiny rounded portion has a zero monetary amount.
ALTER TABLE session_ledger ADD COLUMN paid_lot BOOLEAN;
ALTER TABLE session_ledger ADD CONSTRAINT ck_session_paid_lot CHECK(paid_lot IS DISTINCT FROM FALSE OR lot_amount IS NULL OR lot_amount=0);

-- A5-04: one immutable, atomic settlement per confirmed transfer quote.
CREATE TABLE enrollment_transfers (
 id SERIAL PRIMARY KEY,
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 student_id INTEGER NOT NULL REFERENCES students(id),
 from_class_id INTEGER NOT NULL REFERENCES classes(id),
 to_class_id INTEGER NOT NULL REFERENCES classes(id),
 tuition_plan_id INTEGER REFERENCES tuition_plans(id),
 quote_hash VARCHAR(64) NOT NULL,
 currency_code VARCHAR(3),
 sessions INTEGER NOT NULL CHECK (sessions>=0),
 paid_sessions INTEGER NOT NULL CHECK (paid_sessions>=0 AND paid_sessions<=sessions),
 source_value NUMERIC(18,2) NOT NULL CHECK (source_value>=0),
 target_unit_price NUMERIC(24,8) NOT NULL CHECK(target_unit_price>=0),
 catalog_value NUMERIC(18,2) NOT NULL CHECK (catalog_value>=0),
 destination_value NUMERIC(18,2) NOT NULL CHECK (destination_value>=0),
 difference NUMERIC(18,2) NOT NULL,
 invoice_id INTEGER REFERENCES invoices(id),
 actor_user_id INTEGER REFERENCES users(id),
 reason VARCHAR(500),
 capacity_override_reason VARCHAR(500),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_transfer_quote UNIQUE(root_tenant_id,quote_hash),
 CONSTRAINT ck_transfer_different_classes CHECK(from_class_id<>to_class_id),
 CONSTRAINT ck_transfer_value_conserved CHECK(destination_value=source_value+difference)
);
CREATE INDEX idx_transfer_student ON enrollment_transfers(root_tenant_id,student_id,created_at);
ALTER TABLE invoices ADD COLUMN enrollment_transfer_id INTEGER UNIQUE REFERENCES enrollment_transfers(id);
CREATE UNIQUE INDEX uq_transfer_bank_reference ON invoices(custodian_node_id,payment_reference)
 WHERE enrollment_transfer_id IS NOT NULL AND payment_method='BANK_TRANSFER' AND payment_reference IS NOT NULL;

-- The credit is denominated in money and restricted to tuition, never converted to wallet points.
-- C8 will add spending/application flows; these rows already preserve the liability and original money custodian.
CREATE TABLE tuition_credit_ledger (
 id SERIAL PRIMARY KEY,
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 student_id INTEGER NOT NULL REFERENCES students(id),
 transfer_id INTEGER NOT NULL REFERENCES enrollment_transfers(id),
 source_revenue_id INTEGER NOT NULL REFERENCES revenue_ledger(id),
 custodian_node_id INTEGER REFERENCES partners(id),
 currency_code VARCHAR(3) NOT NULL,
 entry_type VARCHAR(24) NOT NULL DEFAULT 'TRANSFER_CREDIT' CHECK(entry_type='TRANSFER_CREDIT'),
 amount NUMERIC(18,2) NOT NULL CHECK(amount>0),
 actor_user_id INTEGER REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT uq_transfer_credit_source UNIQUE(transfer_id,source_revenue_id)
);
CREATE INDEX idx_tuition_credit_student ON tuition_credit_ledger(root_tenant_id,student_id,currency_code);
ALTER TABLE student_classes ADD COLUMN enrollment_transfer_id INTEGER REFERENCES enrollment_transfers(id),
                            ADD COLUMN transfer_policy_snapshot JSONB,
                            ADD COLUMN transfer_terms_version VARCHAR(255);

ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger ADD CONSTRAINT revenue_ledger_source_type_check CHECK(source_type IN (
 'REGISTRATION_FEE','MOOVPASS_STANDALONE','MOOVPASS_TOPUP','REGISTRATION_REVERSAL',
 'GUEST_ORDER','EVENT_TICKET','EVENT_TICKET_REVERSAL','POINT_REDEMPTION','POINT_REDEMPTION_REVERSAL',
 'POINT_TOPUP','POINT_TOPUP_VOID','POINT_REFUND','POINT_SPEND_OFFSET','POINT_SPEND_OFFSET_REVERSAL',
 'ENROLLMENT_REFUND','ENROLLMENT_TRANSFER_OUT','ENROLLMENT_TRANSFER_IN'));
