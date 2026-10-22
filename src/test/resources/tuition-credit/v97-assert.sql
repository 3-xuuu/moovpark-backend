INSERT INTO point_ledger VALUES(51,20,'CREDIT_MIGRATION',11,-60,0,99);
INSERT INTO revenue_ledger VALUES(61,'POINT_CREDIT_MIGRATION',11,41,-6.00,-6.00,0,1,NULL,1);
INSERT INTO tuition_credit_ledger(id,exit_id,source_revenue_id,student_id,root_tenant_id,entry_type,amount,currency_code,
 custodian_node_id,actor_user_id,point_migration_ledger_id) VALUES(71,31,41,5,1,'LEGACY_POINT_CREDIT',6.00,'USD',1,99,51);
DO $$
DECLARE rejected BOOLEAN; scenario INTEGER;
BEGIN
 FOR scenario IN 1..6 LOOP
  rejected:=false;
  BEGIN
   CASE scenario
    WHEN 1 THEN UPDATE tuition_credit_ledger SET student_id=6 WHERE id=71;
    WHEN 2 THEN UPDATE tuition_credit_ledger SET currency_code='VND' WHERE id=71;
    WHEN 3 THEN UPDATE point_ledger SET paid_delta=-59 WHERE id=51;
    WHEN 4 THEN UPDATE revenue_ledger SET gross_amount=-6.01 WHERE id=61;
    WHEN 5 THEN UPDATE tuition_credit_ledger SET custodian_node_id=2 WHERE id=71;
    WHEN 6 THEN UPDATE point_ledger SET actor_user_id=1 WHERE id=51;
   END CASE;
   INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
    points,amount,currency_code,quote_hash,actor_user_id) VALUES(51,11,31,61,71,60,6.00,'USD',repeat('a',64),99);
  EXCEPTION WHEN raise_exception THEN rejected:=true;
  END;
  IF NOT rejected THEN RAISE EXCEPTION 'Invalid partial scenario % accepted',scenario; END IF;
 END LOOP;
END $$;
INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
 points,amount,currency_code,quote_hash,actor_user_id) VALUES(51,11,31,61,71,60,6.00,'USD',repeat('a',64),99);

-- A historical order returns the other 40 points. A second conversion gets the final cent.
INSERT INTO point_ledger VALUES(52,20,'CREDIT_MIGRATION',11,-40,0,99);
INSERT INTO revenue_ledger VALUES(62,'POINT_CREDIT_MIGRATION',11,41,-4.01,-4.01,0,1,NULL,1);
INSERT INTO tuition_credit_ledger(id,exit_id,source_revenue_id,student_id,root_tenant_id,entry_type,amount,currency_code,
 custodian_node_id,actor_user_id,point_migration_ledger_id) VALUES(72,31,41,5,1,'LEGACY_POINT_CREDIT',4.01,'USD',1,99,52);
DO $$
DECLARE rejected BOOLEAN:=false;
BEGIN
 BEGIN
  INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
   points,amount,currency_code,quote_hash,actor_user_id) VALUES(52,11,31,62,72,40,4.00,'USD',repeat('b',64),99);
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'Lost final cent was accepted'; END IF;
END $$;
INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
 points,amount,currency_code,quote_hash,actor_user_id) VALUES(52,11,31,62,72,40,4.01,'USD',repeat('b',64),99);

INSERT INTO point_ledger VALUES(53,20,'CREDIT_MIGRATION',11,-1,0,99);
INSERT INTO revenue_ledger VALUES(63,'POINT_CREDIT_MIGRATION',11,41,-0.10,-0.10,0,1,NULL,1);
INSERT INTO tuition_credit_ledger(id,exit_id,source_revenue_id,student_id,root_tenant_id,entry_type,amount,currency_code,
 custodian_node_id,actor_user_id,point_migration_ledger_id) VALUES(73,31,41,5,1,'LEGACY_POINT_CREDIT',0.10,'USD',1,99,53);
DO $$
DECLARE rejected BOOLEAN:=false;
BEGIN
 BEGIN
  INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
   points,amount,currency_code,quote_hash,actor_user_id) VALUES(53,11,31,63,73,1,0.10,'USD',repeat('d',64),99);
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'Conversion beyond original entitlement accepted'; END IF;
END $$;

DO $$
DECLARE rejected BOOLEAN:=false;
BEGIN
 BEGIN
  INSERT INTO legacy_tuition_credit_conversions(point_ledger_id,topup_id,exit_id,revenue_ledger_id,credit_entry_id,
   points,amount,currency_code,quote_hash,actor_user_id) VALUES(50,10,30,60,70,100,10.01,'USD',repeat('c',64),99);
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'V96 full migration was converted again'; END IF;
 IF (SELECT SUM(points) FROM legacy_tuition_credit_conversions WHERE topup_id=11)<>100
  OR (SELECT SUM(amount) FROM legacy_tuition_credit_conversions WHERE topup_id=11)<>10.01 THEN
  RAISE EXCEPTION 'Partial conversions failed conservation';
 END IF;
 IF (SELECT COUNT(*) FROM legacy_tuition_credit_migrations WHERE topup_id=10)<>1 THEN
  RAISE EXCEPTION 'V96 receipt was changed';
 END IF;
END $$;
