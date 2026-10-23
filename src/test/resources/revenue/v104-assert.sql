CREATE FUNCTION assert_currency_rejected(statement TEXT) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    BEGIN
        EXECUTE statement;
    EXCEPTION WHEN check_violation THEN
        RETURN;
    END;
    RAISE EXCEPTION 'Currency rule accepted invalid statement: %', statement;
END;
$$;

DO $$ BEGIN
    IF NOT EXISTS(SELECT 1 FROM invoices WHERE id=1 AND currency_code IS NULL AND amount=12.34)
       OR NOT EXISTS(SELECT 1 FROM revenue_ledger WHERE id=1 AND currency_code IS NULL AND gross_amount=12.34) THEN
        RAISE EXCEPTION 'V104 relabelled or changed legacy amounts';
    END IF;
END; $$;

INSERT INTO invoices(id,amount,currency_code) VALUES(2,12.34,'USD'),(3,500000,'VND');
INSERT INTO revenue_ledger(id,gross_amount,currency_code) VALUES(2,12.34,'USD'),(3,500000,'VND');
SELECT assert_currency_rejected('INSERT INTO invoices(id,currency_code) VALUES(4,''usd'')');
SELECT assert_currency_rejected('INSERT INTO invoices(id,currency_code) VALUES(4,''US'')');
SELECT assert_currency_rejected('INSERT INTO invoices(id,currency_code) VALUES(4,''U1D'')');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,currency_code) VALUES(4,''usd'')');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,currency_code) VALUES(4,''US'')');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,currency_code) VALUES(4,''U1D'')');
SELECT assert_currency_rejected('UPDATE invoices SET currency_code=''USD'' WHERE id=1');
SELECT assert_currency_rejected('UPDATE invoices SET currency_code=NULL WHERE id=2');
SELECT assert_currency_rejected('UPDATE invoices SET currency_code=''VND'' WHERE id=2');
SELECT assert_currency_rejected('UPDATE revenue_ledger SET currency_code=''USD'' WHERE id=1');
SELECT assert_currency_rejected('UPDATE revenue_ledger SET currency_code=NULL WHERE id=2');
SELECT assert_currency_rejected('UPDATE revenue_ledger SET currency_code=''VND'' WHERE id=2');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,gross_amount,reverses_entry_id,currency_code) VALUES(4,-1,2,''VND'')');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,gross_amount,reverses_entry_id,currency_code) VALUES(4,-1,2,NULL)');
SELECT assert_currency_rejected('INSERT INTO revenue_ledger(id,gross_amount,reverses_entry_id,currency_code) VALUES(4,-1,1,''USD'')');
INSERT INTO revenue_ledger(id,gross_amount,reverses_entry_id,currency_code) VALUES(4,-1,2,'USD'),(5,-1,1,NULL);
-- Currency cannot be bypassed by repointing a negative adjustment.
SELECT assert_currency_rejected('UPDATE revenue_ledger SET reverses_entry_id=3 WHERE id=4');
UPDATE invoices SET note='exported' WHERE id IN (1,2,3);
UPDATE invoices SET currency_code=currency_code WHERE id IN (1,2,3);
DO $$ BEGIN
    IF (SELECT count(*) FROM invoices WHERE note='exported') <> 3
       OR NOT EXISTS(SELECT 1 FROM revenue_ledger WHERE id=4 AND gross_amount=-1 AND currency_code='USD')
       OR NOT EXISTS(SELECT 1 FROM revenue_ledger WHERE id=5 AND gross_amount=-1 AND currency_code IS NULL) THEN
        RAISE EXCEPTION 'Matching adjustment or invoice metadata update did not survive';
    END IF;
END; $$;
SELECT 'V104 currency snapshot fixture passed';
