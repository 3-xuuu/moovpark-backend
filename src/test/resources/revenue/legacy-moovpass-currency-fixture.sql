CREATE TABLE users (id INTEGER PRIMARY KEY);
INSERT INTO users (id) VALUES (9);

CREATE TABLE moov_pass_keys (
    id INTEGER PRIMARY KEY,
    issue_price NUMERIC(18,2),
    remaining_sessions INTEGER,
    key_code VARCHAR(20)
);
INSERT INTO moov_pass_keys (id, issue_price, remaining_sessions, key_code)
VALUES (1, 100, 5, 'legacy'), (2, 0, 1, 'free');
