DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM moov_pass_keys WHERE id=1 AND issue_price=100
        AND remaining_sessions=5 AND key_code='legacy' AND issue_currency_code IS NULL) THEN
        RAISE EXCEPTION 'V105 rewrote legacy key evidence';
    END IF;
END;
$$;

INSERT INTO moov_pass_keys (id, issue_price, remaining_sessions, key_code, issue_currency_code)
VALUES (2, 30.00, 3, 'known', 'USD');
-- Old writer remains compatible with the expanded schema.
INSERT INTO moov_pass_keys (id, issue_price, remaining_sessions, key_code)
VALUES (3, 70.00, 7, 'old-writer');

CREATE FUNCTION expect_pass_currency_rejection(statement TEXT) RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE statement;
    RAISE EXCEPTION 'Expected currency rejection: %', statement;
EXCEPTION WHEN check_violation OR string_data_right_truncation THEN
    NULL;
END;
$$;

SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, ''usd'')');
SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, '''')');
SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, ''US'')');
SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, ''USDD'')');
SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, ''U1D'')');
SELECT expect_pass_currency_rejection('INSERT INTO moov_pass_keys(id, issue_currency_code) VALUES (4, ''€UR'')');
SELECT expect_pass_currency_rejection('UPDATE moov_pass_keys SET issue_currency_code=''VND'' WHERE id=2');
SELECT expect_pass_currency_rejection('UPDATE moov_pass_keys SET issue_currency_code=NULL WHERE id=2');
SELECT expect_pass_currency_rejection('UPDATE moov_pass_keys SET issue_currency_code=''USD'' WHERE id=1');

-- Same-code and unrelated changes remain valid for new and old keys.
UPDATE moov_pass_keys SET issue_currency_code='USD', remaining_sessions=2 WHERE id=2;
UPDATE moov_pass_keys SET issue_currency_code=NULL, remaining_sessions=4 WHERE id=1;
DO $$
BEGIN
    IF (SELECT COUNT(*) FROM moov_pass_keys) <> 3
        OR NOT EXISTS (SELECT 1 FROM moov_pass_keys WHERE id=1 AND remaining_sessions=4
            AND issue_price=100 AND issue_currency_code IS NULL)
        OR NOT EXISTS (SELECT 1 FROM moov_pass_keys WHERE id=2 AND remaining_sessions=2
            AND issue_price=30 AND issue_currency_code='USD')
        OR NOT EXISTS (SELECT 1 FROM moov_pass_keys WHERE id=3 AND remaining_sessions=7
            AND issue_price=70 AND issue_currency_code IS NULL) THEN
        RAISE EXCEPTION 'Currency constraints lost preservation or rejected allowed metadata';
    END IF;
END;
$$;
SELECT 'Standalone V105 fixture passed';
