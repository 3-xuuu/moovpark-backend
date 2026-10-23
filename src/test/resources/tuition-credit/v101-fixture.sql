-- Apply after the V93/V94 fixture schemas and migrations, without v94-assert.sql.
ALTER TABLE partners ADD COLUMN parent_id INTEGER;
UPDATE partners SET parent_id=1 WHERE id=2;
INSERT INTO partners(id) VALUES(3);
ALTER TABLE students ADD COLUMN root_tenant_id INTEGER DEFAULT 1;
ALTER TABLE invoices ADD COLUMN registration_request_id INTEGER,ADD COLUMN partner_id INTEGER,
 ADD COLUMN amount NUMERIC(18,2),ADD COLUMN status TEXT,ADD COLUMN payment_provider TEXT,
 ADD COLUMN bank_info_snapshot TEXT,ADD COLUMN confirmed_by INTEGER;
ALTER TABLE tuition_charges ADD COLUMN registration_request_id INTEGER DEFAULT 100,
 ADD COLUMN class_id INTEGER DEFAULT 1,
 ADD COLUMN student_id INTEGER DEFAULT 1,ADD COLUMN partner_id INTEGER DEFAULT 1,
 ADD COLUMN total_amount NUMERIC(18,2) DEFAULT 100.01,ADD COLUMN currency_code TEXT DEFAULT 'USD',
 ADD COLUMN status TEXT DEFAULT 'DUE',ADD COLUMN invoice_id INTEGER;
CREATE TABLE registration_requests(id INTEGER PRIMARY KEY,student_id INTEGER,class_id INTEGER,partner_id INTEGER);
INSERT INTO registration_requests VALUES(100,1,1,1),(101,2,1,1);
INSERT INTO tuition_charges(id) SELECT generate_series(7,20);
INSERT INTO revenue_ledger VALUES(2,'REGISTRATION_FEE');
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,exit_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(10,1,1,1,1,1,'USD','EXIT_CREDIT',1000),(11,1,2,2,2,2,'USD','EXIT_CREDIT',100),
       (12,1,1,1,2,2,'USD','EXIT_CREDIT',100);
-- A full-credit receipt issued by V94 is not rewritten or reclassified by V101.
INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,tuition_credit_charge_id)
 VALUES(90,100,1,1,'CONFIRMED','TUITION_CREDIT',6);
INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,6,10,1,1,'USD','CHARGE_APPLICATION',-1);
SELECT setval(pg_get_serial_sequence('tuition_credit_ledger','id'),20,true);
