-- C12 read-only reconciliation. Run after V111; review source documents before changing any ledger row.
-- Rows with NULL cash evidence need classification. Safe fallback sources are included for visibility.
SELECT r.complex_id,
       r.source_type,
       r.currency_code,
       COUNT(*) AS rows_without_cash_evidence,
       SUM(r.gross_amount) AS signed_gross_without_cash_evidence
  FROM revenue_ledger r
 WHERE r.cash_movement_amount IS NULL
 GROUP BY r.complex_id, r.source_type, r.currency_code
 ORDER BY r.complex_id, r.source_type, r.currency_code;

-- CREDIT point top-ups never collect new money. A nonzero cash value conflicts with their source document.
SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS point_topup_id,
       r.currency_code,
       r.gross_amount,
       r.cash_movement_amount
  FROM revenue_ledger r
  JOIN point_topups t ON t.id = r.source_ref_id
                     AND t.root_partner_id = r.complex_id
 WHERE r.source_type = 'POINT_TOPUP'
   AND t.channel = 'CREDIT'
   AND r.cash_movement_amount IS DISTINCT FROM 0
 ORDER BY r.complex_id, r.id;

-- Duplicate POINT_TOPUP references need manual review; V111 does not classify any of their rows.
SELECT r.source_ref_id AS point_topup_id,
       COUNT(*) AS ledger_rows,
       MIN(r.complex_id) AS first_root_id,
       MAX(r.complex_id) AS last_root_id
  FROM revenue_ledger r
 WHERE r.source_type = 'POINT_TOPUP'
 GROUP BY r.source_ref_id
HAVING COUNT(*) > 1
 ORDER BY r.source_ref_id;

-- CREDIT rows with mismatched source evidence remain unclassified by V111 and need document review.
SELECT r.id AS revenue_ledger_id,
       r.complex_id,
       r.source_ref_id AS point_topup_id,
       r.zone_id,
       r.custodian_node_id,
       r.gross_amount,
       t.root_partner_id,
       t.amount AS point_topup_amount
  FROM revenue_ledger r
  JOIN point_topups t ON t.id = r.source_ref_id
 WHERE r.source_type = 'POINT_TOPUP'
   AND t.channel = 'CREDIT'
   AND (r.complex_id IS DISTINCT FROM t.root_partner_id
        OR r.zone_id IS NOT NULL
        OR r.custodian_node_id IS DISTINCT FROM t.root_partner_id
        OR r.gross_amount IS DISTINCT FROM t.amount)
 ORDER BY r.complex_id, r.id;
