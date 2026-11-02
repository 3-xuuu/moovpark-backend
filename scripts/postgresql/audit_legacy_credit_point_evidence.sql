-- Read-only CREDIT history review. Run after V110 on an authorized data copy.
-- An absent receipt or mismatched source needs document review; do not infer a replacement top-up from balances.
SELECT p.id AS point_ledger_id,
       w.root_partner_id,
       p.wallet_id,
       p.entry_type,
       p.ref_id AS source_topup_id,
       p.paid_delta,
       p.created_at,
       t.wallet_id AS source_wallet_id,
       t.root_partner_id AS source_root_id,
       t.channel AS source_channel,
       t.status AS source_status
  FROM point_ledger p
  JOIN point_wallets w ON w.id = p.wallet_id
  LEFT JOIN point_topups t ON t.id = p.ref_id
 WHERE p.entry_type IN ('TOPUP', 'TOPUP_VOID', 'CREDIT_MIGRATION')
   AND p.paid_delta <> 0
   AND (t.id IS NULL
        OR t.wallet_id IS DISTINCT FROM p.wallet_id
        OR t.root_partner_id IS DISTINCT FROM w.root_partner_id)
 ORDER BY w.root_partner_id, p.wallet_id, p.id;

-- Positive paid ADJUST has no money source; negative ADJUST needs reviewed lot allocation.
SELECT p.id AS point_ledger_id,
       w.root_partner_id,
       p.wallet_id,
       p.paid_delta,
       COUNT(r.id) AS allocation_rows,
       COALESCE(SUM(r.points), 0) AS allocated_points
  FROM point_ledger p
  JOIN point_wallets w ON w.id = p.wallet_id
  LEFT JOIN legacy_point_allocation_reviews r ON r.debit_ledger_id = p.id
 WHERE p.entry_type = 'ADJUST'
   AND p.paid_delta <> 0
   AND EXISTS (SELECT 1 FROM point_topups t WHERE t.wallet_id = p.wallet_id AND t.channel = 'CREDIT')
 GROUP BY p.id, w.root_partner_id, p.wallet_id, p.paid_delta
HAVING p.paid_delta > 0
    OR COUNT(r.id) = 0
    OR COALESCE(SUM(r.points), 0) <> -p.paid_delta
 ORDER BY w.root_partner_id, p.wallet_id, p.id;

-- A paid CREDIT top-up needs exactly one matching TOPUP credit in its own wallet.
SELECT t.id AS point_topup_id,
       t.root_partner_id,
       t.wallet_id,
       t.paid_points,
       COUNT(p.id) AS topup_ledger_rows,
       COALESCE(SUM(p.paid_delta), 0) AS recorded_paid_points
  FROM point_topups t
  LEFT JOIN point_ledger p ON p.wallet_id = t.wallet_id
                          AND p.entry_type = 'TOPUP'
                          AND p.ref_id = t.id
 WHERE t.channel = 'CREDIT'
   AND t.status = 'PAID'
 GROUP BY t.id, t.root_partner_id, t.wallet_id, t.paid_points
HAVING COUNT(p.id) <> 1
    OR COALESCE(SUM(p.paid_delta), 0) <> t.paid_points
 ORDER BY t.root_partner_id, t.wallet_id, t.id;

-- Each paid CREDIT top-up must link one WALLET_CREDIT exit for the same student root and amount.
SELECT t.id AS point_topup_id,
       t.root_partner_id,
       t.wallet_id,
       t.amount,
       COUNT(x.id) AS linked_exits,
       COUNT(x.id) FILTER (WHERE x.outcome = 'WALLET_CREDIT'
                            AND x.amount_returned = t.amount
                            AND s.root_tenant_id = t.root_partner_id) AS matching_exits
  FROM point_topups t
  LEFT JOIN enrollment_exits x ON x.point_topup_id = t.id
  LEFT JOIN students s ON s.id = x.student_id
 WHERE t.channel = 'CREDIT'
   AND t.status = 'PAID'
 GROUP BY t.id, t.root_partner_id, t.wallet_id, t.amount
HAVING COUNT(x.id) <> 1
    OR COUNT(x.id) FILTER (WHERE x.outcome = 'WALLET_CREDIT'
                             AND x.amount_returned = t.amount
                             AND s.root_tenant_id = t.root_partner_id) <> 1
 ORDER BY t.root_partner_id, t.wallet_id, t.id;

-- Every CREDIT_MIGRATION debit needs an exact V96 or V97 conversion receipt.
SELECT p.id AS point_ledger_id,
       w.root_partner_id,
       p.wallet_id,
       p.ref_id AS source_topup_id,
       p.paid_delta,
       m.topup_id AS full_receipt_topup_id,
       c.topup_id AS partial_receipt_topup_id
  FROM point_ledger p
  JOIN point_wallets w ON w.id = p.wallet_id
  LEFT JOIN legacy_tuition_credit_migrations m ON m.point_ledger_id = p.id
  LEFT JOIN legacy_tuition_credit_conversions c ON c.point_ledger_id = p.id
 WHERE p.entry_type = 'CREDIT_MIGRATION'
   AND (p.ref_id IS NULL
        OR p.paid_delta >= 0
        OR (m.topup_id IS NULL AND c.topup_id IS NULL)
        OR (m.topup_id IS NOT NULL AND c.topup_id IS NOT NULL)
        OR (m.topup_id IS NOT NULL AND (m.topup_id IS DISTINCT FROM p.ref_id OR m.points IS DISTINCT FROM -p.paid_delta))
        OR (c.topup_id IS NOT NULL AND (c.topup_id IS DISTINCT FROM p.ref_id OR c.points IS DISTINCT FROM -p.paid_delta)))
 ORDER BY w.root_partner_id, p.wallet_id, p.id;
