-- Legacy counter keys may receive a currency only after an operator records source evidence.
-- Neither partner country nor current price configuration is historical evidence.
CREATE TABLE legacy_moovpass_currency_reviews (
    key_id INTEGER PRIMARY KEY REFERENCES moov_pass_keys(id),
    currency_code VARCHAR(3) NOT NULL CHECK (currency_code COLLATE "C" ~ '^[A-Z]{3}$'),
    evidence_ref VARCHAR(500) NOT NULL CHECK (length(trim(evidence_ref)) > 0),
    actor_user_id INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE FUNCTION check_legacy_moovpass_currency_review() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE legacy_key moov_pass_keys%ROWTYPE;
BEGIN
    SELECT * INTO STRICT legacy_key FROM moov_pass_keys WHERE id = NEW.key_id FOR UPDATE;
    IF legacy_key.issue_currency_code IS NOT NULL OR legacy_key.issue_price IS NULL
        OR legacy_key.issue_price <= 0 THEN
        RAISE EXCEPTION 'Only paid legacy keys with unknown currency may be reviewed'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER legacy_moovpass_currency_review_insert
    BEFORE INSERT ON legacy_moovpass_currency_reviews
    FOR EACH ROW EXECUTE FUNCTION check_legacy_moovpass_currency_review();

CREATE FUNCTION keep_legacy_moovpass_currency_review_immutable() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Legacy key currency review is immutable' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER legacy_moovpass_currency_review_immutable
    BEFORE UPDATE OR DELETE ON legacy_moovpass_currency_reviews
    FOR EACH ROW EXECUTE FUNCTION keep_legacy_moovpass_currency_review_immutable();

CREATE OR REPLACE FUNCTION preserve_moovpass_issue_currency() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.issue_currency_code IS DISTINCT FROM OLD.issue_currency_code THEN
        IF OLD.issue_currency_code IS NOT NULL OR NEW.issue_currency_code IS NULL
            OR NOT EXISTS (
                SELECT 1 FROM legacy_moovpass_currency_reviews review
                WHERE review.key_id = OLD.id AND review.currency_code = NEW.issue_currency_code
            ) THEN
            RAISE EXCEPTION 'Pass issue currency is immutable' USING ERRCODE = '23514';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE FUNCTION require_applied_legacy_moovpass_currency_review() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM moov_pass_keys k
        WHERE k.id = NEW.key_id AND k.issue_currency_code = NEW.currency_code
    ) THEN
        RAISE EXCEPTION 'Legacy key currency review must be applied in the same transaction'
            USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE CONSTRAINT TRIGGER legacy_moovpass_currency_review_applied
    AFTER INSERT ON legacy_moovpass_currency_reviews
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION require_applied_legacy_moovpass_currency_review();
