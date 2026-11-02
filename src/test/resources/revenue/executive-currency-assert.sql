DO $$ BEGIN
    IF (SELECT COUNT(*) FROM executive_selected) <> 1
       OR NOT EXISTS (SELECT 1 FROM executive_selected WHERE currency='USD' AND entries=2) THEN
        RAISE EXCEPTION 'Selected evidence leaked root, sibling, other tenant or dates, or lost inclusive bounds';
    END IF;
    IF (SELECT COUNT(*) FROM executive_mixed) <> 3
       OR NOT EXISTS (SELECT 1 FROM executive_mixed WHERE currency='USD' AND entries=2)
       OR NOT EXISTS (SELECT 1 FROM executive_mixed WHERE currency='VND' AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM executive_mixed WHERE currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Mixed evidence lost NULL or zero rows';
    END IF;
    IF (SELECT COUNT(*) FROM executive_cancelled) <> 2
       OR NOT EXISTS (SELECT 1 FROM executive_cancelled WHERE currency='USD' AND entries=2)
       OR NOT EXISTS (SELECT 1 FROM executive_cancelled WHERE currency='VND' AND entries=1) THEN
        RAISE EXCEPTION 'Fully reversed mixed history lost currency evidence';
    END IF;
    IF (SELECT COUNT(*) FROM executive_root) <> 2
       OR NOT EXISTS (SELECT 1 FROM executive_root WHERE currency='SGD' AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM executive_root WHERE currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Root-own currency scope lost COALESCE semantics';
    END IF;
    IF EXISTS (SELECT 1 FROM executive_empty) THEN
        RAISE EXCEPTION 'Empty selection inherited another currency';
    END IF;
    IF (SELECT COUNT(*) FROM executive_amount) <> 1
       OR NOT EXISTS (SELECT 1 FROM executive_amount WHERE branchid=2 AND bucket=DATE '2026-09-01' AND value=60) THEN
        RAISE EXCEPTION 'Signed revenue amount, scope or month bucket changed';
    END IF;
END; $$;
SELECT 'Executive currency fixture passed';
