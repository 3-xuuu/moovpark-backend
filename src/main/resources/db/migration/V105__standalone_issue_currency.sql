-- New counter sales snapshot the currency of the selected issue-price configuration.
-- Preserve old keys and old writers as unknown; never backfill from current country/config.
ALTER TABLE moov_pass_keys ADD COLUMN issue_currency_code VARCHAR(3);

ALTER TABLE moov_pass_keys ADD CONSTRAINT ck_moovpass_issue_currency_code
    CHECK (issue_currency_code IS NULL OR issue_currency_code COLLATE "C" ~ '^[A-Z]{3}$');

CREATE FUNCTION preserve_moovpass_issue_currency() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.issue_currency_code IS DISTINCT FROM OLD.issue_currency_code THEN
        RAISE EXCEPTION 'Pass issue currency is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER moovpass_issue_currency_immutable
    BEFORE UPDATE ON moov_pass_keys
    FOR EACH ROW EXECUTE FUNCTION preserve_moovpass_issue_currency();
