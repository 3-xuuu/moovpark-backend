-- A first partial receipt is valid and leaves the charge DUE.
INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
VALUES(1,11,30000,'VND','first',repeat('a',64),9);
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;

DO $$
DECLARE rejected BOOLEAN;
BEGIN
 -- Allocations cannot exceed the original debt.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
  VALUES(1,13,80000,'VND','too-much',repeat('b',64),9);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: overpayment was accepted'; END IF;

 -- Receipt currency and status must match the charge.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
  VALUES(1,15,10,'USD','wrong-currency',repeat('c',64),9);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: cross-currency receipt was accepted'; END IF;

 rejected:=false;
 BEGIN
  INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
  VALUES(1,16,10,'VND','pending',repeat('d',64),9);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: unconfirmed receipt was accepted'; END IF;

 -- A paid charge with allocations must be allocated exactly in full.
 rejected:=false;
 BEGIN
  INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
  VALUES(3,17,70000,'VND','underpaid',repeat('e',64),9);
  SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true;
 END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: under-allocated paid charge was accepted'; END IF;
END $$;
SET CONSTRAINTS ALL DEFERRED;

-- The second exact receipt closes the debt.
INSERT INTO tuition_charge_allocations(charge_id,invoice_id,amount,currency_code,idempotency_key,request_hash,created_by)
VALUES(1,12,70000,'VND','second',repeat('f',64),9);
UPDATE tuition_charges SET status='PAID' WHERE id=1;
SET CONSTRAINTS ALL IMMEDIATE;
SET CONSTRAINTS ALL DEFERRED;

DO $$
DECLARE rejected BOOLEAN;
BEGIN
 rejected:=false;
 BEGIN UPDATE tuition_charge_allocations SET amount=1 WHERE invoice_id=11;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: allocation was mutable'; END IF;

 rejected:=false;
 BEGIN DELETE FROM tuition_charge_allocations WHERE invoice_id=11;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: allocation was deletable'; END IF;

 rejected:=false;
 BEGIN UPDATE invoices SET amount=1 WHERE id=11;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: receipt evidence was mutable'; END IF;

 rejected:=false;
 BEGIN UPDATE tuition_charges SET total_amount=90000 WHERE id=1; SET CONSTRAINTS ALL IMMEDIATE;
 EXCEPTION WHEN raise_exception THEN rejected:=true; END;
 IF NOT rejected THEN RAISE EXCEPTION 'FAILED: charge principal was mutable'; END IF;
END $$;

