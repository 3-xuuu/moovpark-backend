-- C12: a legacy CREDIT point top-up converts unused tuition value into points; it does not collect new cash.
-- Match the recorded top-up and root before classifying. Leave orphaned rows and explicit cash evidence unchanged.
UPDATE revenue_ledger r
   SET cash_movement_amount = 0
  FROM point_topups t
 WHERE r.source_type = 'POINT_TOPUP'
   AND r.source_ref_id = t.id
   AND r.complex_id = t.root_partner_id
   AND r.zone_id IS NULL
   AND r.custodian_node_id = t.root_partner_id
   AND r.gross_amount = t.amount
   AND t.channel = 'CREDIT'
   AND NOT EXISTS (
       SELECT 1 FROM revenue_ledger other
        WHERE other.source_type = 'POINT_TOPUP'
          AND other.source_ref_id = r.source_ref_id
          AND other.id <> r.id
   )
   AND r.cash_movement_amount IS NULL;
