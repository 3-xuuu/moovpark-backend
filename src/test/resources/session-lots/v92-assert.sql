DO $$
BEGIN
 IF NOT EXISTS (SELECT 1 FROM session_ledger WHERE id=1 AND lot_amount=1000000 AND lot_currency='VND' AND unit_price=333333.33333333) THEN RAISE EXCEPTION 'registration/currency inheritance failed'; END IF;
 IF EXISTS (SELECT 1 FROM session_ledger WHERE id IN (2,3,6,9,10,11,12,13) AND lot_amount IS NOT NULL) THEN RAISE EXCEPTION 'ambiguous or unpaid history was priced'; END IF;
 IF NOT EXISTS (SELECT 1 FROM session_ledger WHERE id=4 AND lot_amount=0) THEN RAISE EXCEPTION 'free lot failed'; END IF;
 IF NOT EXISTS (SELECT 1 FROM session_ledger WHERE id=5 AND lot_amount=50 AND lot_currency='USD') THEN RAISE EXCEPTION 'paid topup currency failed'; END IF;
 IF NOT EXISTS (SELECT 1 FROM session_ledger WHERE id=7 AND lot_amount=900 AND lot_currency='VND') THEN RAISE EXCEPTION 'standalone snapshot failed'; END IF;
 IF NOT EXISTS (SELECT 1 FROM session_ledger WHERE id=8 AND lot_amount=400000 AND lot_currency='VND') THEN RAISE EXCEPTION 'unambiguous staff receipt failed'; END IF;
 IF NOT EXISTS (SELECT 1 FROM revenue_ledger WHERE id=2 AND reverses_entry_id=1) THEN RAISE EXCEPTION 'historic refund link failed'; END IF;
 IF EXISTS (SELECT 1 FROM revenue_ledger WHERE id=3 AND reverses_entry_id IS NOT NULL) THEN RAISE EXCEPTION 'unmatched note linked'; END IF;
 RAISE NOTICE 'C2_BACKFILL_ASSERTIONS_PASSED';
END $$;
