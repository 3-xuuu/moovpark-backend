DO $$ BEGIN
 IF NOT EXISTS(SELECT 1 FROM outside_root WHERE branch_id=2 AND custodian=1 AND gross=600)
    OR NOT EXISTS(SELECT 1 FROM outside_branch WHERE custodian=1 AND gross=600) THEN
  RAISE EXCEPTION 'Outside refunds must reduce root and branch custody to 600';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM outside_root WHERE branch_id=2 AND custodian IS NULL AND gross=50)
    OR NOT EXISTS(SELECT 1 FROM outside_branch WHERE custodian IS NULL AND gross=50) THEN
  RAISE EXCEPTION 'Outside refund lost unknown-custodian attribution';
 END IF;
 IF (SELECT COUNT(*) FROM outside_root)<>3 OR (SELECT COUNT(*) FROM outside_branch)<>2
    OR EXISTS(SELECT 1 FROM outside_root WHERE branch_id=8)
    OR NOT EXISTS(SELECT 1 FROM outside_root WHERE branch_id=3 AND gross=200) THEN
  RAISE EXCEPTION 'Outside refund leaked root or branch scope';
 END IF;
 IF NOT EXISTS(SELECT 1 FROM refund_only_root WHERE branch_id=2 AND gross=-400)
    OR NOT EXISTS(SELECT 1 FROM refund_only_branch WHERE custodian=1 AND gross=-400) THEN
  RAISE EXCEPTION 'Outside refund did not retain its negative posting-period amount';
 END IF;
 IF (SELECT COUNT(*) FROM revenue_ledger)<>16 OR (SELECT COUNT(*) FROM enrollment_exits)<>7 THEN
  RAISE EXCEPTION 'Custody reporting changed financial history';
 END IF;
END $$;
SELECT 'Outside custody refund fixture passed';
