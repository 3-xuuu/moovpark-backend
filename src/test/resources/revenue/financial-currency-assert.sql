DO $$ BEGIN
 IF (SELECT COUNT(*) FROM debt_known) <> 1 OR NOT EXISTS (
   SELECT 1 FROM debt_known WHERE currency_code='VND' AND count=2) THEN
   RAISE EXCEPTION 'Debt evidence lost stock-before-start, scope, strict date or status filters';
 END IF;
 IF (SELECT COUNT(*) FROM debt_unknown) <> 2 OR NOT EXISTS (
   SELECT 1 FROM debt_unknown WHERE currency_code IS NULL AND count=1)
   OR NOT EXISTS (SELECT 1 FROM debt_unknown WHERE currency_code='USD' AND count=2) THEN
   RAISE EXCEPTION 'Debt evidence lost zero/negative/fully cancelled rows';
 END IF;
 IF EXISTS (SELECT 1 FROM debt_empty) THEN RAISE EXCEPTION 'Empty debt evidence inherited a currency'; END IF;
 IF (SELECT COUNT(*) FROM debt_amount) <> 1 OR NOT EXISTS (
   SELECT 1 FROM debt_amount WHERE branchid=2 AND curvalue=150 AND prevvalue=100) THEN
   RAISE EXCEPTION 'Debt stock amounts changed';
 END IF;
 IF (SELECT COUNT(*) FROM debt_zero) <> 1 OR NOT EXISTS (
   SELECT 1 FROM debt_zero WHERE branchid=5 AND curvalue=0) THEN
   RAISE EXCEPTION 'Paid-only branch lost existing real zero row';
 END IF;
 IF (SELECT COUNT(*) FROM cost_known) <> 1 OR NOT EXISTS (
   SELECT 1 FROM cost_known WHERE currency='VND' AND count=3) THEN
   RAISE EXCEPTION 'Payroll evidence lost selected branches/status/outer inclusive range';
 END IF;
 IF (SELECT COUNT(*) FROM cost_unknown) <> 2 OR NOT EXISTS (
   SELECT 1 FROM cost_unknown WHERE currency IS NULL AND count=1)
   OR NOT EXISTS (SELECT 1 FROM cost_unknown WHERE currency='USD' AND count=2) THEN
   RAISE EXCEPTION 'Payroll evidence lost previous zero/negative/cancelled currency';
 END IF;
 IF EXISTS (SELECT 1 FROM cost_empty) THEN RAISE EXCEPTION 'Empty payroll inherited another currency'; END IF;
 IF (SELECT COUNT(*) FROM cost_amount) <> 1 OR NOT EXISTS (
   SELECT 1 FROM cost_amount WHERE branchid=2 AND curvalue=250 AND prevvalue=100) THEN
   RAISE EXCEPTION 'Payroll amounts or previous/current windows changed';
 END IF;
END; $$;
SELECT 'Financial currency fixture passed';
