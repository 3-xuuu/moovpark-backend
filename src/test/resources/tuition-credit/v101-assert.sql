CREATE FUNCTION mixed_expect_rejected(statement TEXT,expected_state TEXT DEFAULT 'P0001') RETURNS VOID LANGUAGE plpgsql AS $$
BEGIN
 BEGIN
  EXECUTE statement;
  SET CONSTRAINTS ALL IMMEDIATE;
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Invalid mixed tuition settlement accepted';
 EXCEPTION WHEN OTHERS THEN
  IF SQLSTATE<>expected_state THEN RAISE; END IF;
 END;
 SET CONSTRAINTS ALL DEFERRED;
END $$;

INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,1,10,1,1,'USD','CHARGE_APPLICATION',-30);
INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
 tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(1,100,1,100.01,'CONFIRMED','CASH',2,1,1,30,repeat('a',64));
UPDATE tuition_charges SET status='PAID',invoice_id=1 WHERE id=1;
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
DO $$ BEGIN
 IF (SELECT -SUM(amount) FROM tuition_credit_ledger WHERE charge_id=1)<>30
    OR (SELECT amount-tuition_credit_amount FROM invoices WHERE id=1)<>70.01 THEN
  RAISE EXCEPTION 'Mixed split lost money';
 END IF;
 IF (SELECT tuition_credit_amount FROM invoices WHERE id=90) IS NOT NULL
    OR (SELECT payment_method FROM invoices WHERE id=90)<>'TUITION_CREDIT' THEN
  RAISE EXCEPTION 'Legacy full-credit receipt changed';
 END IF;
END $$;

SELECT mixed_expect_rejected($q$UPDATE invoices SET tuition_credit_amount=29 WHERE id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE invoices SET tuition_credit_payment_hash=NULL,tuition_credit_amount=NULL WHERE id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE invoices SET custodian_node_id=3 WHERE id=1$q$);
SELECT mixed_expect_rejected($q$DELETE FROM invoices WHERE id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE tuition_credit_ledger SET amount=-29 WHERE charge_id=1$q$);
SELECT mixed_expect_rejected($q$DELETE FROM tuition_credit_ledger WHERE charge_id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE tuition_credit_ledger SET amount=900 WHERE id=10$q$);
SELECT mixed_expect_rejected($q$UPDATE tuition_charges SET currency_code='VND' WHERE id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE tuition_charges SET status='DUE' WHERE id=1$q$);
SELECT mixed_expect_rejected($q$DELETE FROM tuition_charges WHERE id=1$q$);
SELECT mixed_expect_rejected($q$UPDATE tuition_charges SET class_id=2 WHERE id=1$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,1,12,2,2,'USD','CHARGE_APPLICATION',-1);
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,12,2,2,'USD','CHARGE_APPLICATION',-1);
 UPDATE tuition_credit_ledger SET charge_id=1 WHERE charge_id=2;
$q$);

SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,101.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,101,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 UPDATE tuition_charges SET registration_request_id=101 WHERE id=2;
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,101,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,2,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);

-- Every invalid receipt is rolled back with its application by the assertion helper.
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-29);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,2,2,11,2,2,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',3,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);
SELECT mixed_expect_rejected($q$
 UPDATE tuition_charges SET currency_code='VND' WHERE id=2;
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,2,10,1,1,'USD','CHARGE_APPLICATION',-30);
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,30,repeat('b',64));
 UPDATE tuition_charges SET status='PAID',invoice_id=2 WHERE id=2;
$q$);

-- Row-level constraints reject impossible splits and missing bank evidence.
SELECT mixed_expect_rejected($q$
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash)
 VALUES(2,100,1,100.01,'CONFIRMED','CASH',1,1,2,100.01,repeat('b',64));
$q$,'23514');
SELECT mixed_expect_rejected($q$
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash,payment_reference)
 VALUES(2,100,1,100.01,'CONFIRMED','BANK_TRANSFER',1,1,2,30,repeat('b',64),'ref');
$q$,'23514');

INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,3,10,1,1,'USD','CHARGE_APPLICATION',-30);
INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
 tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash,payment_reference,bank_info_snapshot)
 VALUES(3,100,1,100.01,'CONFIRMED','BANK_TRANSFER',2,1,3,30,repeat('c',64),'bank-ref','{"id":"bank"}');
UPDATE tuition_charges SET status='PAID',invoice_id=3 WHERE id=3;
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
SELECT mixed_expect_rejected($q$
 INSERT INTO invoices(id,registration_request_id,partner_id,amount,status,payment_method,custodian_node_id,confirmed_by,
  tuition_credit_charge_id,tuition_credit_amount,tuition_credit_payment_hash,payment_reference,bank_info_snapshot)
 VALUES(4,100,1,100.01,'CONFIRMED','BANK_TRANSFER',2,1,4,30,repeat('d',64),'bank-ref','{"id":"bank"}');
$q$,'23505');
DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM tuition_credit_ledger WHERE charge_id=2) OR EXISTS(SELECT 1 FROM invoices WHERE id=2) THEN
  RAISE EXCEPTION 'Rejected mixed payment left partial financial writes';
 END IF;
END $$;
SELECT 'V101 mixed tuition fixture passed';
