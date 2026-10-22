INSERT INTO point_ledger VALUES(50,20,'CREDIT_MIGRATION',10,-100,0,99);
INSERT INTO revenue_ledger VALUES(60,'POINT_CREDIT_MIGRATION',10,40,-10.01,-10.01,0,1,NULL,1);
INSERT INTO tuition_credit_ledger VALUES(70,30,40,5,1,'EXIT_CREDIT',10.01,'USD',1,99);

DO $$
DECLARE rejected BOOLEAN; scenario INTEGER;
BEGIN
 FOR scenario IN 1..8 LOOP
  rejected:=false;
  BEGIN
   CASE scenario
    WHEN 1 THEN UPDATE tuition_credit_ledger SET student_id=6 WHERE id=70;
    WHEN 2 THEN UPDATE tuition_credit_ledger SET currency_code='VND' WHERE id=70;
    WHEN 3 THEN UPDATE tuition_credit_ledger SET amount=10.02 WHERE id=70;
    WHEN 4 THEN UPDATE tuition_credit_ledger SET custodian_node_id=2 WHERE id=70;
    WHEN 5 THEN UPDATE point_ledger SET paid_delta=-99 WHERE id=50;
    WHEN 6 THEN UPDATE revenue_ledger SET gross_amount=-10 WHERE id=60;
    WHEN 7 THEN UPDATE point_topups SET status='VOIDED' WHERE id=10;
    WHEN 8 THEN UPDATE point_ledger SET actor_user_id=1 WHERE id=50;
   END CASE;
   INSERT INTO legacy_tuition_credit_migrations(topup_id,exit_id,point_ledger_id,revenue_ledger_id,credit_entry_id,points,amount,currency_code,actor_user_id)
    VALUES(10,30,50,60,70,100,10.01,'USD',99);
  EXCEPTION WHEN raise_exception THEN rejected:=true;
  END;
  IF NOT rejected THEN RAISE EXCEPTION 'Invalid migration scenario % was accepted',scenario; END IF;
 END LOOP;
END $$;

INSERT INTO legacy_tuition_credit_migrations(topup_id,exit_id,point_ledger_id,revenue_ledger_id,credit_entry_id,points,amount,currency_code,actor_user_id)
 VALUES(10,30,50,60,70,100,10.01,'USD',99);
DO $$
BEGIN
 BEGIN
  INSERT INTO legacy_tuition_credit_migrations SELECT * FROM legacy_tuition_credit_migrations;
  RAISE EXCEPTION 'Duplicate migration accepted';
 EXCEPTION WHEN unique_violation THEN NULL;
 END;
 IF (SELECT SUM(gross_amount) FROM revenue_ledger)<>0 THEN RAISE EXCEPTION 'Revenue was not released'; END IF;
 IF (SELECT SUM(amount) FROM tuition_credit_ledger)<>10.01 THEN RAISE EXCEPTION 'Credit lost cents'; END IF;
END $$;
