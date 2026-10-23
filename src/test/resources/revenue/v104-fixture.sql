CREATE SCHEMA currency_fixture;
SET search_path TO currency_fixture;
CREATE TABLE invoices(id INTEGER PRIMARY KEY, amount NUMERIC(18,2), note TEXT);
CREATE TABLE revenue_ledger(id INTEGER PRIMARY KEY, gross_amount NUMERIC(18,2),
    reverses_entry_id INTEGER REFERENCES revenue_ledger(id), note TEXT);
INSERT INTO invoices VALUES(1, 12.34, 'legacy');
INSERT INTO revenue_ledger VALUES(1, 12.34, NULL, 'legacy');
