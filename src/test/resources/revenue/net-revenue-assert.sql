-- Views are built from the current repository's annotated queries, with fixed test parameters.
DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM net_rev_matrix WHERE branch_id=2 AND current_value=1949999 AND previous_value=100000)
    OR NOT EXISTS(SELECT 1 FROM net_rev_trend WHERE branch_id=2 AND bucket='2026-09-01' AND value=1949999) THEN
  RAISE EXCEPTION 'C12 matrix/trend dropped signed revenue or period boundary';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM net_rev_partners WHERE branch_id=2 AND gross=1949999)
    OR (SELECT SUM(gross) FROM net_rev_partners)<>2949999
    OR (SELECT SUM(gross) FROM net_rev_summary)<>2949999 THEN
  RAISE EXCEPTION 'C12 contributions and summary disagree on signed revenue';
 END IF;
 IF (SELECT COUNT(*) FROM net_rev_matrix)<>2 OR EXISTS(SELECT 1 FROM net_rev_matrix WHERE branch_id IN (1,3,5,8))
    OR NOT EXISTS(SELECT 1 FROM net_rev_matrix WHERE branch_id=4 AND current_value=0)
    OR (SELECT COUNT(*) FROM net_rev_trend)<>2 THEN
  RAISE EXCEPTION 'C12 scope or zero/no-data distinction changed';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM net_rev_churn WHERE branch_id=2 AND value=1)
    OR NOT EXISTS(SELECT 1 FROM net_rev_custody WHERE branch_id=2 AND gross=2450000) THEN
  RAISE EXCEPTION 'C12 phase1 changed independent churn or legacy custody';
 END IF;
END $$;
SELECT 'C12 signed net-revenue fixture passed';
