CREATE FUNCTION transfer_credit_expect_rejected(statement TEXT,expected_state TEXT DEFAULT 'P0001') RETURNS VOID LANGUAGE plpgsql AS $$
BEGIN
 BEGIN
  EXECUTE statement;
  SET CONSTRAINTS ALL IMMEDIATE;
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Invalid credit transfer accepted';
 EXCEPTION WHEN OTHERS THEN IF SQLSTATE<>expected_state THEN RAISE; END IF;
 END;
 SET CONSTRAINTS ALL DEFERRED;
END $$;
CREATE FUNCTION fixture_credit_transfer(movement_id INTEGER,funding NUMERIC DEFAULT 100.01,lot_quantity INTEGER DEFAULT 8,
 receipt_amount NUMERIC DEFAULT 100.01,lot_amount NUMERIC DEFAULT 200.01,lot_currency TEXT DEFAULT 'USD',issuer INTEGER DEFAULT 10,
 student INTEGER DEFAULT 1,destination INTEGER DEFAULT 2,link_receipt BOOLEAN DEFAULT TRUE,
 source_override INTEGER DEFAULT NULL,custodian_override INTEGER DEFAULT NULL) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE credit tuition_credit_ledger%ROWTYPE;
BEGIN
 SELECT * INTO credit FROM tuition_credit_ledger WHERE id=issuer;
 INSERT INTO enrollment_transfers(id,root_tenant_id,student_id,from_class_id,to_class_id,quote_hash,currency_code,
  sessions,paid_sessions,source_value,target_unit_price,catalog_value,destination_value,difference,actor_user_id)
 VALUES(movement_id,1,student,1,destination,lpad(movement_id::TEXT,64,'c'),'USD',8,8,100,25.00125,200.01,200.01,100.01,1);
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,applied_transfer_id,credit_entry_id,source_revenue_id,
  custodian_node_id,currency_code,entry_type,amount)
 VALUES(credit.root_tenant_id,credit.student_id,movement_id,issuer,COALESCE(source_override,credit.source_revenue_id),COALESCE(custodian_override,credit.custodian_node_id),
  credit.currency_code,'TRANSFER_APPLICATION',-funding);
 INSERT INTO invoices(id,enrollment_transfer_id,partner_id,amount,status,payment_method,confirmed_by)
 VALUES(4000+movement_id,movement_id,1,receipt_amount,'CONFIRMED','TUITION_CREDIT',1);
 IF link_receipt THEN UPDATE enrollment_transfers SET invoice_id=4000+movement_id WHERE id=movement_id; END IF;
 INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(4000+movement_id,student,destination,20,'TRANSFER_IN',lot_quantity,'TRANSFER_PRICED',movement_id,lot_amount,lot_currency);
END $$;
SELECT fixture_credit_transfer(10);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
DO $$ BEGIN
 IF (SELECT -SUM(amount) FROM tuition_credit_ledger WHERE applied_transfer_id=10)<>100.01
    OR (SELECT amount FROM invoices WHERE enrollment_transfer_id=10)<>100.01
    OR (SELECT lot_amount FROM session_ledger WHERE ref_type='TRANSFER_PRICED' AND ref_id=10)<>200.01
    OR (SELECT quantity FROM session_ledger WHERE ref_type='TRANSFER_PRICED' AND ref_id=10)<>8
    OR (SELECT entry_type FROM tuition_credit_ledger WHERE applied_transfer_id=10)<>'TRANSFER_APPLICATION' THEN
  RAISE EXCEPTION 'Credit transfer lost exact money or sessions';
 END IF;
 IF (SELECT amount FROM invoices WHERE tuition_credit_topup_id=10)<>100.01
    OR (SELECT tuition_credit_amount FROM invoices WHERE id=1)<>30
    OR (SELECT amount FROM invoices WHERE id=90)<>1 THEN
  RAISE EXCEPTION 'V103 changed existing charge/top-up settlements';
 END IF;
END $$;
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,99)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,7)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,99)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,199)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'EUR')$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',10,2)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',10,1,3)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',14)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',10,1,2,FALSE)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',10,1,2,TRUE,2)$q$);
SELECT transfer_credit_expect_rejected($q$SELECT fixture_credit_transfer(11,100.01,8,100.01,200.01,'USD',10,1,2,TRUE,NULL,3)$q$);

-- OLD and NEW membership must both reject mutation of settled evidence.
SELECT transfer_credit_expect_rejected($q$UPDATE enrollment_transfers SET student_id=2 WHERE id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE enrollment_transfers SET currency_code='EUR' WHERE id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE enrollment_transfers SET quote_hash=lpad('new',64,'z') WHERE id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE enrollment_transfers SET invoice_id=NULL WHERE id=10$q$);
SELECT transfer_credit_expect_rejected($q$DELETE FROM enrollment_transfers WHERE id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE invoices SET payment_method='CASH' WHERE enrollment_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE invoices SET enrollment_transfer_id=NULL WHERE enrollment_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE invoices SET amount=99 WHERE enrollment_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$DELETE FROM invoices WHERE enrollment_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE invoices SET enrollment_transfer_id=10,tuition_credit_charge_id=NULL WHERE id=90$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE session_ledger SET quantity=7 WHERE ref_type='TRANSFER_PRICED' AND ref_id=10$q$);
SELECT transfer_credit_expect_rejected($q$DELETE FROM session_ledger WHERE ref_type='TRANSFER_PRICED' AND ref_id=10$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE session_ledger SET ref_type='TRANSFER_PRICED',ref_id=10 WHERE id=1$q$);
SELECT transfer_credit_expect_rejected($q$UPDATE tuition_credit_ledger SET amount=-99 WHERE applied_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$DELETE FROM tuition_credit_ledger WHERE applied_transfer_id=10$q$);
SELECT transfer_credit_expect_rejected($q$INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,applied_transfer_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,10,10,1,1,'USD','TRANSFER_APPLICATION',-1)$q$,'23505');
SELECT transfer_credit_expect_rejected($q$INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,applied_transfer_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,10,12,2,2,'USD','TRANSFER_APPLICATION',-1)$q$);
SELECT transfer_credit_expect_rejected($q$INSERT INTO session_ledger(id,student_id,class_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(6000,1,2,'TRANSFER_IN',1,'TRANSFER_GIFT',10,0,'USD')$q$);

-- Shared budget spans registration, top-up and transfer applications.
DO $$ DECLARE available NUMERIC;
BEGIN
 SELECT 1000+SUM(amount) INTO available FROM tuition_credit_ledger WHERE credit_entry_id=10;
 PERFORM transfer_credit_expect_rejected(format('SELECT fixture_credit_transfer(11,%s)',available+0.01));
 PERFORM transfer_credit_expect_rejected(format('INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,7,10,1,1,''USD'',''CHARGE_APPLICATION'',%s)',-available-0.01));
END $$;

-- Fresh VND settlement proves whole-unit amounts and existing issuance compatibility.
INSERT INTO enrollment_transfers(id,root_tenant_id,student_id,from_class_id,to_class_id,quote_hash,currency_code,
 sessions,paid_sessions,source_value,target_unit_price,catalog_value,destination_value,difference,actor_user_id)
 VALUES(20,1,1,1,2,lpad('vnd',64,'v'),'VND',8,8,800000,200000,1600000,1600000,800000,1);
INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,applied_transfer_id,credit_entry_id,source_revenue_id,
 custodian_node_id,currency_code,entry_type,amount) VALUES(1,1,20,14,4,2,'VND','TRANSFER_APPLICATION',-800000);
INSERT INTO invoices(id,enrollment_transfer_id,partner_id,amount,status,payment_method,confirmed_by)
 VALUES(4020,20,1,800000,'CONFIRMED','TUITION_CREDIT',1);
UPDATE enrollment_transfers SET invoice_id=4020 WHERE id=20;
INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(4020,1,2,20,'TRANSFER_IN',8,'TRANSFER_PRICED',20,1600000,'VND');
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
-- Historical fractional source value stays in its lot; only the newly paid difference uses whole VND.
INSERT INTO enrollment_transfers(id,root_tenant_id,student_id,from_class_id,to_class_id,quote_hash,currency_code,
 sessions,paid_sessions,source_value,target_unit_price,catalog_value,destination_value,difference,actor_user_id)
 VALUES(21,1,1,1,2,lpad('fraction',64,'f'),'VND',8,8,800000.50,200000,1600000,1600000.50,800000,1);
INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,applied_transfer_id,credit_entry_id,source_revenue_id,
 custodian_node_id,currency_code,entry_type,amount) VALUES(1,1,21,14,4,2,'VND','TRANSFER_APPLICATION',-800000);
INSERT INTO invoices(id,enrollment_transfer_id,partner_id,amount,status,payment_method,confirmed_by)
 VALUES(4021,21,1,800000,'CONFIRMED','TUITION_CREDIT',1);
UPDATE enrollment_transfers SET invoice_id=4021 WHERE id=21;
INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(4021,1,2,20,'TRANSFER_IN',8,'TRANSFER_PRICED',21,1600000.50,'VND');
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
INSERT INTO enrollment_transfers(id,root_tenant_id,student_id,from_class_id,to_class_id,quote_hash,currency_code,
 sessions,paid_sessions,source_value,target_unit_price,catalog_value,destination_value,difference)
 VALUES(30,1,1,1,2,lpad('old',64,'o'),'USD',8,8,100,6.25,50,50,-50);
INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,transfer_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,30,2,2,'USD','TRANSFER_CREDIT',50);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
DO $$ BEGIN
 IF (SELECT -SUM(amount) FROM tuition_credit_ledger WHERE applied_transfer_id=20)<>800000
    OR (SELECT destination_value FROM enrollment_transfers WHERE id=20)<>1600000
    OR (SELECT lot_amount FROM session_ledger WHERE ref_type='TRANSFER_PRICED' AND ref_id=21)<>1600000.50
    OR (SELECT amount FROM tuition_credit_ledger WHERE transfer_id=30)<>50
    OR EXISTS(SELECT 1 FROM enrollment_transfers WHERE id=11)
    OR EXISTS(SELECT 1 FROM tuition_credit_ledger WHERE applied_transfer_id=11) THEN
  RAISE EXCEPTION 'Credit transfer conservation, legacy issuance or rollback failed';
 END IF;
END $$;
SELECT 'V103 tuition-credit transfer fixture passed';
