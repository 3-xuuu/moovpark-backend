INSERT INTO enrollment_transfers(id,root_tenant_id,student_id,from_class_id,to_class_id,tuition_plan_id,quote_hash,currency_code,
 sessions,paid_sessions,source_value,target_unit_price,catalog_value,destination_value,difference,actor_user_id) VALUES
 (1,1,1,1,2,1,repeat('a',64),'VND',8,8,800000,200000,1600000,1600000,800000,1),
 (2,1,1,2,1,1,repeat('b',64),'VND',8,8,800000,50000,400000,400000,-400000,1);
INSERT INTO invoices(custodian_node_id,payment_reference,payment_method,enrollment_transfer_id) VALUES(1,'BANK-REF','BANK_TRANSFER',1);
INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,transfer_id,source_revenue_id,custodian_node_id,currency_code,amount)
 VALUES(1,1,2,1,1,'VND',400000);
UPDATE session_ledger SET paid_lot=TRUE WHERE id=2;
DO $$
BEGIN
 BEGIN
  UPDATE enrollment_transfers SET difference=799999 WHERE id=1;
  RAISE EXCEPTION 'unbalanced transfer was allowed';
 EXCEPTION WHEN check_violation THEN NULL;
 END;
 BEGIN
  INSERT INTO invoices(custodian_node_id,payment_reference,payment_method,enrollment_transfer_id) VALUES(1,'BANK-REF','BANK_TRANSFER',2);
  RAISE EXCEPTION 'duplicate bank evidence was allowed';
 EXCEPTION WHEN unique_violation THEN NULL;
 END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,transfer_id,source_revenue_id,currency_code,amount) VALUES(1,1,2,1,'VND',400000);
  RAISE EXCEPTION 'duplicate tuition credit was allowed';
 EXCEPTION WHEN unique_violation THEN NULL;
 END;
 BEGIN
  UPDATE tuition_credit_ledger SET amount=-1 WHERE transfer_id=2;
  RAISE EXCEPTION 'negative issued credit was allowed';
 EXCEPTION WHEN check_violation THEN NULL;
 END;
 BEGIN
  UPDATE session_ledger SET paid_lot=FALSE WHERE id=1;
  RAISE EXCEPTION 'positive amount was marked as a gift';
 EXCEPTION WHEN check_violation THEN NULL;
 END;
 INSERT INTO revenue_ledger VALUES(2,'ENROLLMENT_TRANSFER_OUT'),(3,'ENROLLMENT_TRANSFER_IN');
END $$;
SELECT 'TRANSFER_V93_ASSERTIONS_PASSED';
