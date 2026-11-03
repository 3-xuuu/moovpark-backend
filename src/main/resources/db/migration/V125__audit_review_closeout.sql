-- Audit 2026-11-02: P3-5, P4-5, P4-8.

-- P3-5: a root can receive new unknown-currency rows after its first review. Keep review history
-- instead of making root_id the primary key, and let the service append a new revision.
ALTER TABLE legacy_revenue_currency_reviews DROP CONSTRAINT IF EXISTS legacy_revenue_currency_reviews_pkey;
ALTER TABLE legacy_revenue_currency_reviews ADD COLUMN id BIGSERIAL PRIMARY KEY;
CREATE INDEX ix_legacy_revenue_currency_reviews_root
    ON legacy_revenue_currency_reviews(root_id, created_at DESC);

-- P4-5: application code blocks conversion on a disputed wallet; the database must too.
CREATE FUNCTION block_disputed_legacy_credit() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF EXISTS (
  SELECT 1 FROM legacy_point_allocation_disputes d
  JOIN point_topups t ON t.wallet_id=d.wallet_id
  WHERE t.id=NEW.topup_id
    AND NOT EXISTS (SELECT 1 FROM legacy_point_allocation_corrections c WHERE c.wallet_id=d.wallet_id)
 ) THEN RAISE EXCEPTION 'Legacy credit conversion is blocked while the wallet allocation is disputed'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_legacy_credit_migration_not_disputed
 BEFORE INSERT ON legacy_tuition_credit_migrations
 FOR EACH ROW EXECUTE FUNCTION block_disputed_legacy_credit();
CREATE TRIGGER trg_legacy_credit_conversion_not_disputed
 BEFORE INSERT ON legacy_tuition_credit_conversions
 FOR EACH ROW EXECUTE FUNCTION block_disputed_legacy_credit();

-- P4-8: keep gross-era held_by_root separate from the cash snapshot. New periods store the cash
-- breakdown explicitly so totals never mix gross and cash bases.
ALTER TABLE branch_settlement_periods ADD COLUMN held_by_root_cash numeric(18,2);
UPDATE branch_settlement_periods
   SET held_by_root_cash = held_by_root
 WHERE collected_cash IS NOT NULL;
ALTER TABLE branch_settlement_periods DROP CONSTRAINT IF EXISTS ck_branch_settlement_cash_snapshot;
ALTER TABLE branch_settlement_periods
    ADD CONSTRAINT ck_branch_settlement_cash_snapshot
    CHECK (
        (collected_cash IS NULL AND held_by_branch_cash IS NULL
         AND held_by_root_cash IS NULL AND unknown_custody_cash IS NULL)
        OR (collected_cash IS NOT NULL AND held_by_branch_cash IS NOT NULL
            AND held_by_root_cash IS NOT NULL AND unknown_custody_cash IS NOT NULL
            AND collected_cash = held_by_branch_cash + held_by_root_cash + unknown_custody_cash)
    );
