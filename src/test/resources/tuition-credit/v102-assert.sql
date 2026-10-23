CREATE FUNCTION topup_expect_rejected(statement TEXT,expected_state TEXT DEFAULT 'P0001') RETURNS VOID LANGUAGE plpgsql AS $$
BEGIN
 BEGIN
  EXECUTE statement;
  SET CONSTRAINTS ALL IMMEDIATE;
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Invalid credit top-up accepted';
 EXCEPTION WHEN OTHERS THEN IF SQLSTATE<>expected_state THEN RAISE; END IF;
 END;
 SET CONSTRAINTS ALL DEFERRED;
END $$;
CREATE FUNCTION fixture_credit_topup(request_id INTEGER,funding NUMERIC DEFAULT NULL,lot_quantity INTEGER DEFAULT NULL,
 receipt_amount NUMERIC DEFAULT NULL,lot_amount NUMERIC DEFAULT NULL,lot_currency TEXT DEFAULT NULL,
 mark_paid BOOLEAN DEFAULT TRUE,issuer INTEGER DEFAULT 10) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE request moov_pass_topup_requests%ROWTYPE; credit tuition_credit_ledger%ROWTYPE;
BEGIN
 SELECT * INTO request FROM moov_pass_topup_requests WHERE id=request_id;
 SELECT * INTO credit FROM tuition_credit_ledger WHERE id=issuer;
 INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,topup_request_id,credit_entry_id,source_revenue_id,
  custodian_node_id,currency_code,entry_type,amount)
 VALUES(credit.root_tenant_id,credit.student_id,request_id,issuer,credit.source_revenue_id,
  credit.custodian_node_id,credit.currency_code,'TOPUP_APPLICATION',-COALESCE(funding,request.total_amount));
 INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(1000+request_id,request.student_id,1,request.moov_pass_key_id,'PURCHASE',COALESCE(lot_quantity,request.approved_sessions),
  'TOPUP_TUITION_CREDIT',request_id,COALESCE(lot_amount,request.total_amount),COALESCE(lot_currency,request.currency_code));
 INSERT INTO invoices(id,moov_pass_key_id,partner_id,amount,status,payment_method,confirmed_by,tuition_credit_topup_id)
 VALUES(1000+request_id,request.moov_pass_key_id,request.partner_id,COALESCE(receipt_amount,request.total_amount),
  'CONFIRMED','TUITION_CREDIT',1,request_id);
 IF mark_paid THEN UPDATE moov_pass_topup_requests SET status='PAID',paid_at=CURRENT_TIMESTAMP WHERE id=request_id; END IF;
END $$;

SELECT fixture_credit_topup(10);
UPDATE moov_pass_keys SET total_sessions=15,remaining_sessions=5 WHERE id=20;
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;
DO $$ BEGIN
 IF (SELECT SUM(amount) FROM tuition_credit_ledger WHERE topup_request_id=10)<>-100.01
    OR (SELECT quantity FROM session_ledger WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=10)<>5
    OR (SELECT lot_amount FROM session_ledger WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=10)<>100.01
    OR (SELECT amount FROM invoices WHERE tuition_credit_topup_id=10)<>100.01
    OR (SELECT remaining_sessions FROM moov_pass_keys WHERE id=20)<>5 THEN
  RAISE EXCEPTION 'Credit top-up lost money or sessions';
 END IF;
 IF (SELECT tuition_credit_topup_id FROM invoices WHERE id=90) IS NOT NULL
    OR (SELECT tuition_credit_amount FROM invoices WHERE id=1)<>30 THEN
  RAISE EXCEPTION 'Old full-credit or mixed receipt changed';
 END IF;
END $$;

SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,99)$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,NULL,4)$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,NULL,NULL,99)$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,NULL,NULL,NULL,99)$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,NULL,NULL,NULL,NULL,'EUR')$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(11,NULL,NULL,NULL,NULL,NULL,FALSE)$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET student_id=2 WHERE id=11; SELECT fixture_credit_topup(11)$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET partner_id=3 WHERE id=11; SELECT fixture_credit_topup(11)$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET currency_code='EUR' WHERE id=11; SELECT fixture_credit_topup(11)$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET currency_code='VND' WHERE id=11;
 SELECT fixture_credit_topup(11,NULL,NULL,NULL,NULL,NULL,TRUE,13)$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET approved_sessions=0 WHERE id=11; SELECT fixture_credit_topup(11)$q$);

-- Append-only protects OLD and NEW membership, including reassigning an unrelated debit.
SELECT topup_expect_rejected($q$UPDATE tuition_credit_ledger SET amount=-1 WHERE topup_request_id=10$q$);
SELECT topup_expect_rejected($q$DELETE FROM tuition_credit_ledger WHERE topup_request_id=10$q$);
SELECT topup_expect_rejected($q$UPDATE tuition_credit_ledger SET amount=900 WHERE id=10$q$);
SELECT topup_expect_rejected($q$UPDATE tuition_credit_ledger SET charge_id=NULL,entry_type='TOPUP_APPLICATION',topup_request_id=10 WHERE charge_id=6$q$);
SELECT topup_expect_rejected($q$UPDATE session_ledger SET quantity=4 WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=10$q$);
SELECT topup_expect_rejected($q$DELETE FROM session_ledger WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=10$q$);
SELECT topup_expect_rejected($q$UPDATE session_ledger SET ref_type='TOPUP_TUITION_CREDIT',ref_id=10 WHERE id=1$q$);
SELECT topup_expect_rejected($q$UPDATE invoices SET amount=99 WHERE tuition_credit_topup_id=10$q$);
SELECT topup_expect_rejected($q$UPDATE invoices SET tuition_credit_topup_id=NULL WHERE tuition_credit_topup_id=10$q$);
SELECT topup_expect_rejected($q$DELETE FROM invoices WHERE tuition_credit_topup_id=10$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET approved_sessions=4 WHERE id=10$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET currency_code='EUR' WHERE id=10$q$);
SELECT topup_expect_rejected($q$UPDATE moov_pass_topup_requests SET status='APPROVED' WHERE id=10$q$);
SELECT topup_expect_rejected($q$DELETE FROM moov_pass_topup_requests WHERE id=10$q$);
SELECT topup_expect_rejected($q$INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,topup_request_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,10,10,1,1,'USD','TOPUP_APPLICATION',-1)$q$,'23505');
SELECT topup_expect_rejected($q$INSERT INTO invoices(id,moov_pass_key_id,partner_id,amount,status,payment_method,confirmed_by,tuition_credit_topup_id)
 VALUES(2000,20,1,100.01,'CONFIRMED','TUITION_CREDIT',1,10)$q$,'23505');

-- Both kinds of application share one issuance cap, after the committed top-up debit.
DO $$ DECLARE available NUMERIC;
BEGIN
 SELECT 1000+SUM(amount) INTO available FROM tuition_credit_ledger WHERE credit_entry_id=10;
 PERFORM topup_expect_rejected(format('INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,7,10,1,1,''USD'',''CHARGE_APPLICATION'',%s)',-available-0.01));
 PERFORM topup_expect_rejected(format('SELECT fixture_credit_topup(11,%s)',available+0.01));
END $$;

-- Existing history (even cancelled/rejected) blocks settlement; settled credit blocks new external records.
INSERT INTO tuition_payment_intents VALUES(1,'MOOVPASS_TOPUP',12,'CANCELLED');
INSERT INTO manual_payment_proofs VALUES(1,'MOOVPASS_TOPUP',13,'REJECTED');
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(12)$q$);
SELECT topup_expect_rejected($q$SELECT fixture_credit_topup(13)$q$);
SELECT topup_expect_rejected($q$INSERT INTO tuition_payment_intents VALUES(2,'MOOVPASS_TOPUP',10,'PENDING')$q$);
SELECT topup_expect_rejected($q$INSERT INTO manual_payment_proofs VALUES(2,'MOOVPASS_TOPUP',10,'PENDING')$q$);
SELECT topup_expect_rejected($q$UPDATE tuition_payment_intents SET source_ref_id=10 WHERE id=1$q$);
SELECT topup_expect_rejected($q$UPDATE manual_payment_proofs SET source_ref_id=10 WHERE id=1$q$);

-- Orphaned debit/lot cannot commit without its unique paid receipt.
SELECT topup_expect_rejected($q$INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,topup_request_id,credit_entry_id,
 source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,11,10,1,1,'USD','TOPUP_APPLICATION',-100.01)$q$);
SELECT topup_expect_rejected($q$INSERT INTO session_ledger(id,student_id,class_id,moov_pass_key_id,entry_type,quantity,ref_type,ref_id,lot_amount,lot_currency)
 VALUES(3000,1,1,20,'PURCHASE',5,'TOPUP_TUITION_CREDIT',11,100.01,'USD')$q$);
DO $$ BEGIN
 IF EXISTS(SELECT 1 FROM invoices WHERE tuition_credit_topup_id=11)
    OR EXISTS(SELECT 1 FROM tuition_credit_ledger WHERE topup_request_id=11)
    OR EXISTS(SELECT 1 FROM session_ledger WHERE ref_type='TOPUP_TUITION_CREDIT' AND ref_id=11) THEN
  RAISE EXCEPTION 'Rejected top-up left partial financial writes';
 END IF;
END $$;
SELECT 'V102 tuition-credit top-up fixture passed';
