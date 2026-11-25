-- response_code held varchar(8) but webhook handlers log outcome names / callback statuses
-- (CANCELLED, ALREADY_PROCESSED, AMOUNT_INVALID...) -> commit failure -> webhook 500.
ALTER TABLE payment_ipn_log ALTER COLUMN response_code TYPE varchar(32);
ALTER TABLE payment_ipn_log ALTER COLUMN provider TYPE varchar(32);
