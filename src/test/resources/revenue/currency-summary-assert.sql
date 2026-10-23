DO $$ BEGIN
    IF (SELECT count(*) FROM summary_root) <> 3
       OR NOT EXISTS(SELECT 1 FROM summary_root WHERE currency='USD' AND entries=2)
       OR NOT EXISTS(SELECT 1 FROM summary_root WHERE currency='VND' AND entries=1)
       OR NOT EXISTS(SELECT 1 FROM summary_root WHERE currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Root currency groups lost zero/negative/NULL rows or leaked scope/date';
    END IF;
    IF (SELECT count(*) FROM summary_branch) <> 1
       OR NOT EXISTS(SELECT 1 FROM summary_branch WHERE currency='USD' AND entries=2) THEN
        RAISE EXCEPTION 'Branch currency groups lost inclusive dates or leaked root currencies';
    END IF;
    IF (SELECT count(*) FROM summary_cancelled) <> 2
       OR NOT EXISTS(SELECT 1 FROM summary_cancelled WHERE currency='USD' AND entries=2)
       OR NOT EXISTS(SELECT 1 FROM summary_cancelled WHERE currency='VND' AND entries=1) THEN
        RAISE EXCEPTION 'Net-zero mixed history incorrectly treated as currency-free';
    END IF;
    IF EXISTS(SELECT 1 FROM summary_empty) THEN
        RAISE EXCEPTION 'Empty scope inherited another currency';
    END IF;
END; $$;
SELECT 'Revenue currency summary fixture passed';
