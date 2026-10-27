-- Read-only C12 review list. Historical CLOSED/SETTLED rows have no cash breakdown snapshot.
-- Do not recalculate or backfill them from today's ledger: later postings may differ from close time.
SELECT id AS settlement_period_id,
       root_id,
       branch_id,
       period,
       status,
       currency,
       seller_gross,
       held_by_root,
       net_transfer,
       closed_at,
       settled_at
  FROM branch_settlement_periods
 WHERE collected_cash IS NULL
    OR held_by_branch_cash IS NULL
    OR unknown_custody_cash IS NULL
 ORDER BY period, root_id, branch_id;
