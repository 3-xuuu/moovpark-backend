DO $$ BEGIN
    IF (SELECT COUNT(*) FROM settlement_currencies) <> 5
       OR NOT EXISTS (SELECT 1 FROM settlement_currencies WHERE zone=2 AND currency='USD' AND entries=2)
       OR NOT EXISTS (SELECT 1 FROM settlement_currencies WHERE zone=2 AND currency='VND' AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM settlement_currencies WHERE zone=3 AND currency IS NULL AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM settlement_currencies WHERE zone IS NULL AND currency='SGD' AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM settlement_currencies WHERE zone IS NULL AND currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Settlement currency groups lost scope, inclusive dates, zone, root-own sales, NULL, or zero/negative evidence';
    END IF;
    IF (SELECT COUNT(*) FROM settlement_branch_currencies) <> 2
       OR NOT EXISTS (SELECT 1 FROM settlement_branch_currencies WHERE currency='USD' AND entries=2)
       OR NOT EXISTS (SELECT 1 FROM settlement_branch_currencies WHERE currency='VND' AND entries=1) THEN
        RAISE EXCEPTION 'Branch currency evidence lost mixed net-zero history or scope/date bounds';
    END IF;
    IF EXISTS (SELECT 1 FROM settlement_empty_currencies) THEN
        RAISE EXCEPTION 'Empty settlement scope inherited another tenant currency';
    END IF;
END; $$;
SELECT 'Settlement currency fixture passed';
