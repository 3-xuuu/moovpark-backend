DO $$
DECLARE rejected BOOLEAN; scenario INTEGER;
BEGIN
 FOR scenario IN 1..6 LOOP
  rejected:=false;
  BEGIN
   CASE scenario
    WHEN 1 THEN INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
     VALUES(2,20,3,10,80,'receipt',repeat('a',64),99);
    WHEN 2 THEN INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
     VALUES(1,20,3,12,80,'receipt',repeat('a',64),99);
    WHEN 3 THEN INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
     VALUES(1,20,3,13,80,'receipt',repeat('a',64),99);
    WHEN 4 THEN INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
     VALUES(1,20,3,10,79,'receipt',repeat('a',64),99);
    WHEN 5 THEN INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
     VALUES(1,20,3,10,101,'receipt',repeat('a',64),99);
    WHEN 6 THEN
     INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
      VALUES(1,20,3,10,30,'receipt',repeat('a',64),99);
     INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
      VALUES(1,20,3,11,50,'another-receipt',repeat('a',64),100);
   END CASE;
   SET CONSTRAINTS trg_legacy_point_allocation_total IMMEDIATE;
  EXCEPTION WHEN raise_exception THEN rejected:=true;
  END;
  IF NOT rejected THEN RAISE EXCEPTION 'Invalid allocation scenario % accepted',scenario; END IF;
 END LOOP;
END $$;

INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
 VALUES(1,20,3,10,30,'receipt',repeat('a',64),99),(1,20,3,11,50,'receipt',repeat('a',64),99);
SET CONSTRAINTS trg_legacy_point_allocation_total IMMEDIATE;
SET CONSTRAINTS trg_legacy_point_allocation_total DEFERRED;
DO $$
BEGIN
 BEGIN
  UPDATE legacy_point_allocation_reviews SET points=31 WHERE debit_ledger_id=3 AND source_topup_id=10;
  RAISE EXCEPTION USING ERRCODE='P0002',MESSAGE='Reviewed allocation was editable';
 EXCEPTION WHEN raise_exception THEN NULL;
 END;
 BEGIN
  DELETE FROM legacy_point_allocation_reviews WHERE debit_ledger_id=3;
  RAISE EXCEPTION USING ERRCODE='P0002',MESSAGE='Reviewed allocation was deletable';
 EXCEPTION WHEN raise_exception THEN NULL;
 END;
 BEGIN
  INSERT INTO legacy_point_allocation_reviews(root_tenant_id,wallet_id,debit_ledger_id,source_topup_id,points,evidence_ref,review_hash,actor_user_id)
   VALUES(1,20,3,10,30,'receipt',repeat('a',64),99);
  RAISE EXCEPTION 'Duplicate allocation was accepted';
 EXCEPTION WHEN unique_violation THEN NULL;
 END;
 IF (SELECT SUM(points) FROM legacy_point_allocation_reviews WHERE debit_ledger_id=3)<>80 THEN
  RAISE EXCEPTION 'Reviewed portions failed debit conservation';
 END IF;
END $$;
