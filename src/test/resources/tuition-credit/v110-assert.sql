-- V110: a manual paid-point reduction accepts reviewed allocation, and only reductions of paid points are accepted.
INSERT INTO point_ledger VALUES(7,20,'ADJUST',-80,NULL),(8,20,'ADJUST',50,NULL),(9,20,'BONUS_GRANT',-80,NULL);
INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
 VALUES(1,20,7,10,30,'adjust-receipt',repeat('b',64),99),(1,20,7,11,50,'adjust-receipt',repeat('b',64),99);
SET CONSTRAINTS trg_legacy_point_allocation_total IMMEDIATE;
SET CONSTRAINTS trg_legacy_point_allocation_total DEFERRED;
DO $$
DECLARE rejected BOOLEAN; debit INTEGER;
BEGIN
 FOREACH debit IN ARRAY ARRAY[8,9] LOOP
  rejected:=false;
  BEGIN
   INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
    VALUES(1,20,debit,10,50,'adjust-receipt',repeat('b',64),99);
   SET CONSTRAINTS trg_legacy_point_allocation_total IMMEDIATE;
  EXCEPTION WHEN raise_exception THEN rejected:=true;
  END;
  IF NOT rejected THEN RAISE EXCEPTION 'Debit % must not accept allocation evidence',debit; END IF;
 END LOOP;
END $$;
