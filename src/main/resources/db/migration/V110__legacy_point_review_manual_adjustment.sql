-- Allow allocation evidence for a manual reduction of paid points (ADJUST, paid_delta < 0) in addition to REDEEM and REFUND.
-- Everything else in the V98 guard is unchanged: same wallet, original TOPUP source of the same root, reviewer and evidence retained.
CREATE OR REPLACE FUNCTION check_legacy_point_allocation_review() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE debit point_ledger%ROWTYPE;
BEGIN
 -- Serialize all portions of the same debit, including callers bypassing the application.
 SELECT * INTO STRICT debit FROM point_ledger WHERE id=NEW.debit_ledger_id FOR UPDATE;
 IF debit.wallet_id<>NEW.wallet_id OR debit.entry_type NOT IN ('REDEEM','REFUND','ADJUST') OR debit.paid_delta>=0
  OR NOT EXISTS (
   SELECT 1 FROM point_wallets w JOIN point_topups t ON t.wallet_id=w.id AND t.root_partner_id=w.root_partner_id
   JOIN point_ledger source ON source.wallet_id=w.id AND source.entry_type='TOPUP' AND source.ref_id=t.id
    AND source.paid_delta=t.paid_points AND source.id<debit.id
   WHERE w.id=NEW.wallet_id AND w.root_partner_id=NEW.root_tenant_id AND t.id=NEW.source_topup_id
    AND t.paid_points>=NEW.points
  ) OR EXISTS (
   SELECT 1 FROM legacy_point_allocation_reviews r WHERE r.debit_ledger_id=NEW.debit_ledger_id
    AND (r.evidence_ref<>NEW.evidence_ref OR r.review_hash<>NEW.review_hash OR r.actor_user_id<>NEW.actor_user_id)
  ) THEN RAISE EXCEPTION 'Point allocation evidence must retain its wallet, debit, original source and reviewer'; END IF;
 RETURN NEW;
END $$;
