-- Minimal pre-V105 key table: exercise the actual expansion without inferring legacy currency.
CREATE TABLE moov_pass_keys (
    id INTEGER PRIMARY KEY,
    issue_price NUMERIC(18,2),
    remaining_sessions INTEGER,
    key_code VARCHAR(20)
);
INSERT INTO moov_pass_keys (id, issue_price, remaining_sessions, key_code)
VALUES (1, 100.00, 5, 'legacy');
