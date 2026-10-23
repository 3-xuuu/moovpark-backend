-- Extend the V93/V94/V101 fixture after its assertions, matching the pre-V102 shape.
ALTER TABLE tuition_credit_ledger ADD COLUMN point_migration_ledger_id INTEGER;
ALTER TABLE invoices ADD COLUMN moov_pass_key_id INTEGER;
ALTER TABLE session_ledger ADD COLUMN student_id INTEGER,ADD COLUMN class_id INTEGER,
 ADD COLUMN moov_pass_key_id INTEGER,ADD COLUMN entry_type TEXT,ADD COLUMN quantity INTEGER,
 ADD COLUMN ref_type TEXT,ADD COLUMN ref_id INTEGER,ADD COLUMN lot_currency TEXT;
CREATE TABLE moov_pass_keys(id INTEGER PRIMARY KEY,student_id INTEGER,class_id INTEGER,partner_id INTEGER,
 pass_type INTEGER,total_sessions INTEGER,remaining_sessions INTEGER);
INSERT INTO moov_pass_keys VALUES(20,1,1,1,3,10,0);
CREATE TABLE moov_pass_topup_requests(id INTEGER PRIMARY KEY,moov_pass_key_id INTEGER,student_id INTEGER,
 partner_id INTEGER,approved_sessions INTEGER,total_amount NUMERIC(18,2),currency_code TEXT,status TEXT,paid_at TIMESTAMP);
INSERT INTO moov_pass_topup_requests
 SELECT n,20,1,1,5,100.01,'USD','APPROVED',NULL FROM generate_series(10,30) n;
CREATE TABLE tuition_payment_intents(id INTEGER PRIMARY KEY,source_type TEXT,source_ref_id INTEGER,status TEXT);
CREATE TABLE manual_payment_proofs(id INTEGER PRIMARY KEY,source_type TEXT,source_ref_id INTEGER,status TEXT);
INSERT INTO revenue_ledger VALUES(3,'MOOVPASS_TOPUP');
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,exit_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(13,1,1,2,3,1,'VND','EXIT_CREDIT',200);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
