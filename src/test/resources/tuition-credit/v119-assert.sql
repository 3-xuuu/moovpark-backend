-- V119: an online hold stays inside its issuance, its charge scope, and its terminal transition.
-- Every rejection below must come from the database, not from the service layer.

-- A hold matching its pending intent, DUE charge and FIFO parts is accepted.
INSERT INTO tuition_credit_holds VALUES(50,7,1,3,'USD',30.00,repeat('a',64),'ACTIVE','2026-11-01 10:30:00',99);
INSERT INTO tuition_credit_hold_parts VALUES(50,10,25.00),(50,11,5.00);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;

DO $$
DECLARE rejected BOOLEAN; checks TEXT[]:=ARRAY['over-held issuance','part total mismatch','cross-scope part','intent amount mismatch'];
BEGIN
 -- 1. Issuance 10 has 40.00 and 25.00 is already held: another 20.00 must be refused.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_credit_holds VALUES(51,8,1,3,'USD',30.00,repeat('b',64),'ACTIVE','2026-11-01 10:30:00',99);
  INSERT INTO tuition_credit_hold_parts VALUES(51,10,20.00),(51,11,10.00);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: over-held issuance was accepted'; END IF;

 -- 2. Parts must add up to the header amount.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_credit_holds VALUES(52,8,1,3,'USD',30.00,repeat('c',64),'ACTIVE','2026-11-01 10:30:00',99);
  INSERT INTO tuition_credit_hold_parts VALUES(52,10,10.00);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: under-summed hold parts were accepted'; END IF;

 -- 3. A part from another student/root must be refused even when the total matches.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_credit_holds VALUES(54,8,1,3,'USD',30.00,repeat('d',64),'ACTIVE','2026-11-01 10:30:00',99);
  INSERT INTO tuition_credit_hold_parts VALUES(54,20,30.00);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: cross-scope hold part was accepted'; END IF;

 -- 4. The hold plus the intent must equal the charge total (intent 53 is 71.01, hold 30.00, charge 100.01).
 rejected:=false;
 BEGIN
  INSERT INTO tuition_credit_holds VALUES(53,7,1,3,'USD',30.00,repeat('e',64),'ACTIVE','2026-11-01 10:30:00',99);
  INSERT INTO tuition_credit_hold_parts VALUES(53,11,30.00);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold that breaks the charge total was accepted'; END IF;

 -- 5. The header cannot point at a different intent expiry than the pending intent.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_credit_holds VALUES(55,8,1,3,'USD',30.00,repeat('f',64),'ACTIVE','2026-11-01 11:30:00',99);
  INSERT INTO tuition_credit_hold_parts VALUES(55,11,30.00);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: divergent hold expiry was accepted'; END IF;
END $$;
SET CONSTRAINTS ALL DEFERRED;

DO $$
DECLARE rejected BOOLEAN;
BEGIN
 -- Identity columns, amount, expiry and actor stay immutable.
 rejected:=false;
 BEGIN UPDATE tuition_credit_holds SET amount=31.00 WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold amount was mutable'; END IF;

 rejected:=false;
 BEGIN UPDATE tuition_credit_holds SET request_hash=repeat('9',64) WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold request hash was mutable'; END IF;

 rejected:=false;
 BEGIN UPDATE tuition_credit_holds SET status='ACTIVE' WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: an ACTIVE hold update was accepted'; END IF;

 -- A terminal transition needs its timestamp; without it the update must fail.
 rejected:=false;
 BEGIN UPDATE tuition_credit_holds SET status='CONSUMED' WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: terminal transition without settled_at was accepted'; END IF;

 rejected:=false;
 BEGIN UPDATE tuition_credit_hold_parts SET amount=26.00 WHERE intent_id=50 AND credit_entry_id=10;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold part was mutable'; END IF;

 rejected:=false;
 BEGIN DELETE FROM tuition_credit_hold_parts WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold part was deletable'; END IF;

 rejected:=false;
 BEGIN DELETE FROM tuition_credit_holds WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: hold header was deletable'; END IF;
END $$;

-- Exactly one terminal transition is allowed, and it frees the held issuance afterwards.
UPDATE tuition_credit_holds SET status='CONSUMED',settled_at=CURRENT_TIMESTAMP WHERE intent_id=50;

DO $$
DECLARE rejected BOOLEAN;
BEGIN
 rejected:=false;
 BEGIN UPDATE tuition_credit_holds SET status='RELEASED',settled_at=CURRENT_TIMESTAMP WHERE intent_id=50;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: a second terminal transition was accepted'; END IF;
END $$;
