DO $$ BEGIN
    IF (SELECT COUNT(*) FROM matrix_selected) <> 1
       OR NOT EXISTS (SELECT 1 FROM matrix_selected WHERE currency='VND' AND entries=3) THEN
        RAISE EXCEPTION 'Matrix currency evidence lost selected scope, root, negative rows or inclusive outer bounds';
    END IF;
    IF (SELECT COUNT(*) FROM matrix_previous_unknown) <> 2
       OR NOT EXISTS (SELECT 1 FROM matrix_previous_unknown WHERE currency IS NULL AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM matrix_previous_unknown WHERE currency='VND' AND entries=3) THEN
        RAISE EXCEPTION 'Matrix currency evidence omitted unknown zero from previous period';
    END IF;
    IF (SELECT COUNT(*) FROM matrix_cancelled) <> 2
       OR NOT EXISTS (SELECT 1 FROM matrix_cancelled WHERE currency='USD' AND entries=2)
       OR NOT EXISTS (SELECT 1 FROM matrix_cancelled WHERE currency='VND' AND entries=1) THEN
        RAISE EXCEPTION 'Matrix currency evidence omitted fully reversed previous history or current zero';
    END IF;
    IF (SELECT COUNT(*) FROM matrix_root) <> 2
       OR NOT EXISTS (SELECT 1 FROM matrix_root WHERE currency='SGD' AND entries=1)
       OR NOT EXISTS (SELECT 1 FROM matrix_root WHERE currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Matrix root-own evidence lost COALESCE semantics';
    END IF;
    IF EXISTS (SELECT 1 FROM matrix_empty) THEN
        RAISE EXCEPTION 'Empty matrix scope inherited another currency';
    END IF;
    IF (SELECT COUNT(*) FROM matrix_gap) <> 1
       OR NOT EXISTS (SELECT 1 FROM matrix_gap WHERE currency IS NULL AND entries=1) THEN
        RAISE EXCEPTION 'Conservative matrix evidence lost fractional gap row inside outer bounds';
    END IF;
    IF (SELECT COUNT(*) FROM matrix_amount) <> 1
       OR NOT EXISTS (SELECT 1 FROM matrix_amount WHERE branchid=2 AND curvalue=60 AND prevvalue=40) THEN
        RAISE EXCEPTION 'Matrix signed current/previous amounts or inclusive scopes changed';
    END IF;
END; $$;
SELECT 'Matrix currency fixture passed';
