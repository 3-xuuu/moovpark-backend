CREATE FUNCTION expect_legacy_currency_rejection(statement TEXT) RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE statement;
    RAISE EXCEPTION 'Expected currency rejection: %', statement;
EXCEPTION WHEN check_violation OR raise_exception THEN
    IF SQLERRM LIKE 'Expected currency rejection:%' THEN RAISE; END IF;
END;
$$;

SELECT expect_legacy_currency_rejection(
    'UPDATE moov_pass_keys SET issue_currency_code=''USD'' WHERE id=1');
SELECT expect_legacy_currency_rejection(
    'INSERT INTO legacy_moovpass_currency_reviews (key_id,currency_code,evidence_ref,actor_user_id) VALUES (2,''USD'',''receipt 2'',9)');
SELECT expect_legacy_currency_rejection(
    'INSERT INTO legacy_moovpass_currency_reviews (key_id,currency_code,evidence_ref,actor_user_id) VALUES (1,''USD'','' '',9)');

-- Evidence and currency update must commit together.
BEGIN;
INSERT INTO legacy_moovpass_currency_reviews (key_id,currency_code,evidence_ref,actor_user_id)
VALUES (1,'USD','receipt 1',9);
SELECT expect_legacy_currency_rejection(
    'UPDATE moov_pass_keys SET issue_currency_code=''VND'' WHERE id=1');
UPDATE moov_pass_keys SET issue_currency_code='USD', remaining_sessions=4 WHERE id=1;
COMMIT;

SELECT expect_legacy_currency_rejection(
    'UPDATE moov_pass_keys SET issue_currency_code=''VND'' WHERE id=1');
SELECT expect_legacy_currency_rejection(
    'UPDATE moov_pass_keys SET issue_currency_code=NULL WHERE id=1');
SELECT expect_legacy_currency_rejection(
    'UPDATE legacy_moovpass_currency_reviews SET evidence_ref=''changed'' WHERE key_id=1');
SELECT expect_legacy_currency_rejection(
    'DELETE FROM legacy_moovpass_currency_reviews WHERE key_id=1');

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM moov_pass_keys WHERE id=1 AND issue_price=100
            AND issue_currency_code='USD' AND remaining_sessions=4
    ) OR NOT EXISTS (
        SELECT 1 FROM legacy_moovpass_currency_reviews
        WHERE key_id=1 AND currency_code='USD' AND evidence_ref='receipt 1' AND actor_user_id=9
    ) OR NOT EXISTS (
        SELECT 1 FROM moov_pass_keys WHERE id=2 AND issue_currency_code IS NULL
    ) THEN
        RAISE EXCEPTION 'Reviewed legacy currency or unrelated key data changed';
    END IF;
END;
$$;
SELECT 'Legacy MoovPass currency review fixture passed';
