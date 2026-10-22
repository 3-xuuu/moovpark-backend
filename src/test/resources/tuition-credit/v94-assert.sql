INSERT INTO tuition_credit_accounts(student_id,root_tenant_id) VALUES(1,1);
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,exit_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(1,1,1,1,1,1,'USD','EXIT_CREDIT',10.01);
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(2,1,1,1,1,1,1,'USD','CHARGE_APPLICATION',-3.00);
SELECT setval(pg_get_serial_sequence('tuition_credit_ledger','id'),10,true);
DO $$ BEGIN
 IF (SELECT SUM(amount) FROM tuition_credit_ledger)<>7.01 THEN RAISE EXCEPTION 'Incorrect credit balance'; END IF;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(1,1,2,1,1,1,'USD','CHARGE_APPLICATION',-7.02);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Overdraw accepted';
 EXCEPTION WHEN raise_exception THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(1,1,2,1,1,1,'VND','CHARGE_APPLICATION',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Wrong currency accepted';
 EXCEPTION WHEN raise_exception THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(1,2,3,1,1,1,'USD','CHARGE_APPLICATION',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Wrong child accepted';
 EXCEPTION WHEN raise_exception THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(2,1,4,1,1,1,'USD','CHARGE_APPLICATION',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Wrong tenant accepted';
 EXCEPTION WHEN raise_exception THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(1,1,5,1,1,2,'USD','CHARGE_APPLICATION',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Wrong custody accepted';
 EXCEPTION WHEN raise_exception THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
   VALUES(1,1,1,1,1,1,'USD','CHARGE_APPLICATION',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Duplicate charge funding accepted';
 EXCEPTION WHEN unique_violation THEN NULL; END;
 BEGIN
  INSERT INTO tuition_credit_ledger(root_tenant_id,student_id,exit_id,source_revenue_id,currency_code,entry_type,amount)
   VALUES(1,1,2,1,'USD','EXIT_CREDIT',-1);
  RAISE EXCEPTION USING ERRCODE='XX000',MESSAGE='Negative issuance accepted';
 EXCEPTION WHEN check_violation THEN NULL; END;
END $$;
INSERT INTO tuition_credit_ledger(id,root_tenant_id,student_id,charge_id,credit_entry_id,source_revenue_id,custodian_node_id,currency_code,entry_type,amount)
 VALUES(50,1,1,6,1,1,1,'USD','CHARGE_APPLICATION',-7.01);
DO $$ BEGIN
 IF (SELECT SUM(amount) FROM tuition_credit_ledger)<>0 THEN RAISE EXCEPTION 'Final cent was lost'; END IF;
END $$;
