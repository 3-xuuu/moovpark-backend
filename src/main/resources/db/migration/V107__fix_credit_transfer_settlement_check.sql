-- V103 named the parameter transfer_ref, which is also a column of invoices (V0). The invoices lookup inside the function
-- failed with "column reference transfer_ref is ambiguous", so every deferred credit-transfer settlement check aborted the
-- commit. Rename the parameter; the body is otherwise identical to V103. Callers pass the argument positionally.
DROP FUNCTION assert_credit_transfer_settlement(INTEGER);

CREATE FUNCTION assert_credit_transfer_settlement(p_transfer_id INTEGER) RETURNS VOID LANGUAGE plpgsql AS $$
DECLARE movement enrollment_transfers%ROWTYPE; receipt invoices%ROWTYPE; funded NUMERIC(18,2); parts INTEGER;
 student_root INTEGER; source_root INTEGER; destination_root INTEGER; destination_seller INTEGER;
 lot_total NUMERIC(18,2); lot_sessions INTEGER;
BEGIN
 SELECT * INTO movement FROM enrollment_transfers WHERE id=p_transfer_id;
 SELECT * INTO receipt FROM invoices WHERE enrollment_transfer_id=p_transfer_id AND payment_method='TUITION_CREDIT';
 IF movement.id IS NULL OR receipt.id IS NULL OR movement.difference<=0 OR movement.currency_code IS NULL
    OR movement.invoice_id IS DISTINCT FROM receipt.id OR receipt.amount IS DISTINCT FROM movement.difference THEN
  RAISE EXCEPTION 'Credit transfer requires its matching positive-difference receipt';
 END IF;
 SELECT root_tenant_id INTO student_root FROM students WHERE id=movement.student_id;
 SELECT COALESCE(p.parent_id,p.id) INTO source_root FROM classes c JOIN partners p ON p.id=c.partner_id WHERE c.id=movement.from_class_id;
 SELECT COALESCE(p.parent_id,p.id),c.partner_id INTO destination_root,destination_seller
 FROM classes c JOIN partners p ON p.id=c.partner_id WHERE c.id=movement.to_class_id;
 IF student_root IS DISTINCT FROM movement.root_tenant_id OR source_root IS DISTINCT FROM movement.root_tenant_id
    OR destination_root IS DISTINCT FROM movement.root_tenant_id OR receipt.partner_id IS DISTINCT FROM destination_seller THEN
  RAISE EXCEPTION 'Credit transfer must retain its student and class tenant';
 END IF;
 SELECT COALESCE(-SUM(amount),0),COUNT(*) INTO funded,parts FROM tuition_credit_ledger WHERE applied_transfer_id=p_transfer_id;
 IF parts=0 OR funded<>movement.difference OR EXISTS(SELECT 1 FROM tuition_credit_ledger c WHERE c.applied_transfer_id=p_transfer_id
    AND (c.entry_type<>'TRANSFER_APPLICATION' OR c.amount>=0 OR c.root_tenant_id<>movement.root_tenant_id
         OR c.student_id<>movement.student_id OR c.currency_code<>movement.currency_code)) THEN
  RAISE EXCEPTION 'Credit transfer must match its credit applications';
 END IF;
 SELECT COALESCE(SUM(lot_amount),0),COALESCE(SUM(quantity),0) INTO lot_total,lot_sessions FROM session_ledger
 WHERE ref_id=p_transfer_id AND ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT');
 IF lot_total<>movement.destination_value OR lot_sessions<>movement.sessions
    OR EXISTS(SELECT 1 FROM session_ledger s WHERE s.ref_id=p_transfer_id AND s.ref_type IN ('TRANSFER_PRICED','TRANSFER_GIFT')
      AND (s.entry_type IS DISTINCT FROM 'TRANSFER_IN' OR s.student_id IS DISTINCT FROM movement.student_id
           OR s.class_id IS DISTINCT FROM movement.to_class_id OR s.lot_currency IS DISTINCT FROM movement.currency_code
           OR s.quantity IS NULL OR s.quantity<=0 OR s.lot_amount IS NULL OR s.lot_amount<0
           OR s.ref_type='TRANSFER_GIFT' AND s.lot_amount<>0)) THEN
  RAISE EXCEPTION 'Credit transfer must match its destination session lots';
 END IF;
 IF movement.currency_code IN ('VND','IDR','JPY','KRW','ISK','XOF','XAF','GNF','CLP','PYG')
    AND movement.difference<>trunc(movement.difference) THEN
  RAISE EXCEPTION 'Credit transfer amount must use the currency minor unit';
 END IF;
END $$;
