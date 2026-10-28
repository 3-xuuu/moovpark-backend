-- Append-only replacement evidence is safe only before any V96/V97 receipt exists in the wallet.
CREATE TABLE legacy_point_allocation_corrections (
 wallet_id INTEGER PRIMARY KEY REFERENCES point_wallets(id),
 root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
 debit_ledger_id INTEGER NOT NULL REFERENCES point_ledger(id),
 review_hash VARCHAR(64) NOT NULL CHECK(review_hash ~ '^[a-f0-9]{64}$'),
 evidence_ref VARCHAR(500) NOT NULL CHECK(length(trim(evidence_ref))>0),
 reason VARCHAR(500) NOT NULL CHECK(length(trim(reason))>0),
 actor_user_id INTEGER NOT NULL REFERENCES users(id),
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE legacy_point_allocation_correction_parts (
 wallet_id INTEGER NOT NULL REFERENCES legacy_point_allocation_corrections(wallet_id),
 source_topup_id INTEGER NOT NULL REFERENCES point_topups(id),
 points INTEGER NOT NULL CHECK(points>0),
 PRIMARY KEY(wallet_id,source_topup_id)
);

CREATE FUNCTION check_legacy_point_allocation_correction_header() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 PERFORM 1 FROM point_wallets WHERE id=NEW.wallet_id FOR UPDATE;
 IF NOT EXISTS (
  SELECT 1 FROM legacy_point_allocation_disputes d
  JOIN point_wallets w ON w.id=d.wallet_id
  WHERE d.wallet_id=NEW.wallet_id AND d.root_tenant_id=NEW.root_tenant_id
    AND d.debit_ledger_id=NEW.debit_ledger_id AND w.root_partner_id=NEW.root_tenant_id
 ) THEN RAISE EXCEPTION 'Correction must replace the disputed debit in the same wallet and root'; END IF;
 IF EXISTS (
  SELECT 1 FROM point_topups t
  LEFT JOIN legacy_tuition_credit_migrations m ON m.topup_id=t.id
  LEFT JOIN legacy_tuition_credit_conversions c ON c.topup_id=t.id
  WHERE t.wallet_id=NEW.wallet_id AND (m.topup_id IS NOT NULL OR c.topup_id IS NOT NULL)
 ) THEN RAISE EXCEPTION 'Allocation correction requires financial compensation'; END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER trg_legacy_point_allocation_correction_header BEFORE INSERT ON legacy_point_allocation_corrections
 FOR EACH ROW EXECUTE FUNCTION check_legacy_point_allocation_correction_header();

CREATE FUNCTION check_legacy_point_allocation_correction_total() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE correction legacy_point_allocation_corrections%ROWTYPE; debit point_ledger%ROWTYPE; total INTEGER;
BEGIN
 SELECT * INTO STRICT correction FROM legacy_point_allocation_corrections WHERE wallet_id=NEW.wallet_id;
 SELECT * INTO STRICT debit FROM point_ledger WHERE id=correction.debit_ledger_id AND wallet_id=correction.wallet_id;
 SELECT COALESCE(SUM(p.points),0) INTO total FROM legacy_point_allocation_correction_parts p WHERE p.wallet_id=NEW.wallet_id;
 IF debit.paid_delta>=0 OR total<>-debit.paid_delta THEN
  RAISE EXCEPTION 'Corrected allocation must equal the disputed paid-point debit';
 END IF;
 IF EXISTS (
  SELECT 1 FROM legacy_point_allocation_correction_parts p
  LEFT JOIN point_topups t ON t.id=p.source_topup_id AND t.wallet_id=correction.wallet_id
    AND t.root_partner_id=correction.root_tenant_id
  WHERE p.wallet_id=NEW.wallet_id AND (t.id IS NULL OR NOT EXISTS (
   SELECT 1 FROM point_ledger source WHERE source.wallet_id=correction.wallet_id
    AND source.entry_type='TOPUP' AND source.ref_id=t.id AND source.paid_delta=t.paid_points
    AND source.id<correction.debit_ledger_id
  ))
 ) THEN RAISE EXCEPTION 'Corrected allocation source must exist in the wallet before the debit'; END IF;
 RETURN NULL;
END $$;
CREATE CONSTRAINT TRIGGER trg_legacy_point_allocation_correction_total
 AFTER INSERT ON legacy_point_allocation_correction_parts DEFERRABLE INITIALLY DEFERRED
 FOR EACH ROW EXECUTE FUNCTION check_legacy_point_allocation_correction_total();
CREATE CONSTRAINT TRIGGER trg_legacy_point_allocation_correction_header_total
 AFTER INSERT ON legacy_point_allocation_corrections DEFERRABLE INITIALLY DEFERRED
 FOR EACH ROW EXECUTE FUNCTION check_legacy_point_allocation_correction_total();

CREATE TRIGGER trg_legacy_point_allocation_correction_immutable
 BEFORE UPDATE OR DELETE ON legacy_point_allocation_corrections
 FOR EACH ROW EXECUTE FUNCTION keep_legacy_point_review_immutable();
CREATE TRIGGER trg_legacy_point_allocation_correction_parts_immutable
 BEFORE UPDATE OR DELETE ON legacy_point_allocation_correction_parts
 FOR EACH ROW EXECUTE FUNCTION keep_legacy_point_review_immutable();
