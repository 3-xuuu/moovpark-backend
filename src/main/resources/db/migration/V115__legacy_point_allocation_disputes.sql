-- Freeze further legacy credit conversions for a wallet with disputed allocation evidence.
-- Existing reviews, point entries, conversion receipts and issued credit stay immutable.
CREATE TABLE legacy_point_allocation_disputes (
 wallet_id INTEGER PRIMARY KEY REFERENCES point_wallets(id),
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 debit_ledger_id INTEGER NOT NULL REFERENCES point_ledger(id),
 evidence_ref VARCHAR(500) NOT NULL CHECK (length(trim(evidence_ref)) > 0),
 reason VARCHAR(500) NOT NULL CHECK (length(trim(reason)) > 0),
 actor_user_id INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE FUNCTION check_legacy_point_allocation_dispute() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NOT EXISTS (
  SELECT 1 FROM point_wallets w
  JOIN point_ledger p ON p.wallet_id = w.id
  JOIN legacy_point_allocation_reviews r ON r.wallet_id = w.id AND r.debit_ledger_id = p.id
  WHERE w.id = NEW.wallet_id AND w.root_partner_id = NEW.root_tenant_id
    AND p.id = NEW.debit_ledger_id
 ) THEN RAISE EXCEPTION 'Dispute must reference reviewed allocation in the same wallet and root'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_legacy_point_allocation_dispute BEFORE INSERT ON legacy_point_allocation_disputes
 FOR EACH ROW EXECUTE FUNCTION check_legacy_point_allocation_dispute();

CREATE TRIGGER trg_legacy_point_allocation_dispute_immutable BEFORE UPDATE OR DELETE ON legacy_point_allocation_disputes
 FOR EACH ROW EXECUTE FUNCTION keep_legacy_point_review_immutable();
