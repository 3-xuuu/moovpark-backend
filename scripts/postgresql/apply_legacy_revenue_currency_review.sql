-- Records the currency evidence of one root and applies it to every unknown-currency revenue row (V114).
-- Usage: psql -v root_id=4 -v currency=VND -v evidence='<document reference>' -v actor_user_id=1 -f apply_legacy_revenue_currency_review.sql
-- Run it only after the source documents prove the currency. It writes data: review the root's rows first.
\set ON_ERROR_STOP on
BEGIN;

INSERT INTO legacy_revenue_currency_reviews(root_id, currency_code, evidence_ref, actor_user_id)
VALUES (:root_id, :'currency', :'evidence', :actor_user_id);

-- Originals first: a reversal must carry the same currency as its original, and that check sees the original's new value.
UPDATE revenue_ledger SET currency_code = :'currency'
 WHERE complex_id = :root_id AND currency_code IS NULL AND reverses_entry_id IS NULL;
UPDATE revenue_ledger SET currency_code = :'currency'
 WHERE complex_id = :root_id AND currency_code IS NULL AND reverses_entry_id IS NOT NULL;

COMMIT;
