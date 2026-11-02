-- Legacy ledger rows (written before V104) have no currency. A root may receive one only after an operator records source
-- evidence. Neither partner country nor current price configuration is historical evidence.
-- One review covers every unknown-currency row of the root, so a root with several historical currencies is not handled here.
CREATE TABLE legacy_revenue_currency_reviews (
    root_id INTEGER PRIMARY KEY REFERENCES partners(id),
    currency_code VARCHAR(3) NOT NULL CHECK (currency_code COLLATE "C" ~ '^[A-Z]{3}$'),
    evidence_ref VARCHAR(500) NOT NULL CHECK (length(trim(evidence_ref)) > 0),
    actor_user_id INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE FUNCTION check_legacy_revenue_currency_review() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM revenue_ledger WHERE complex_id = NEW.root_id AND currency_code IS NULL) THEN
        RAISE EXCEPTION 'Only roots with unknown-currency revenue rows may be reviewed' USING ERRCODE = '23514';
    END IF;
    IF EXISTS (SELECT 1 FROM revenue_ledger
                WHERE complex_id = NEW.root_id AND currency_code IS NOT NULL AND currency_code <> NEW.currency_code) THEN
        RAISE EXCEPTION 'Root already holds revenue rows in another currency' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER legacy_revenue_currency_review_insert
    BEFORE INSERT ON legacy_revenue_currency_reviews
    FOR EACH ROW EXECUTE FUNCTION check_legacy_revenue_currency_review();

CREATE FUNCTION keep_legacy_revenue_currency_review_immutable() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Legacy revenue currency review is immutable' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER legacy_revenue_currency_review_immutable
    BEFORE UPDATE OR DELETE ON legacy_revenue_currency_reviews
    FOR EACH ROW EXECUTE FUNCTION keep_legacy_revenue_currency_review_immutable();

-- Same rule as preserve_transaction_currency (V104, still used by invoices), plus one exception: unknown -> the reviewed currency.
CREATE FUNCTION preserve_revenue_currency() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.currency_code IS DISTINCT FROM OLD.currency_code THEN
        IF OLD.currency_code IS NOT NULL OR NEW.currency_code IS NULL
            OR NOT EXISTS (
                SELECT 1 FROM legacy_revenue_currency_reviews review
                WHERE review.root_id = OLD.complex_id AND review.currency_code = NEW.currency_code
            ) THEN
            RAISE EXCEPTION 'Transaction currency is immutable' USING ERRCODE = '23514';
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER revenue_currency_immutable ON revenue_ledger;
CREATE TRIGGER revenue_currency_immutable
    BEFORE UPDATE ON revenue_ledger
    FOR EACH ROW EXECUTE FUNCTION preserve_revenue_currency();

-- A review is only valid together with its rows: no unknown-currency row may remain when the transaction commits.
CREATE FUNCTION require_applied_legacy_revenue_currency_review() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM revenue_ledger WHERE complex_id = NEW.root_id AND currency_code IS NULL) THEN
        RAISE EXCEPTION 'Legacy revenue currency review must be applied in the same transaction' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE CONSTRAINT TRIGGER legacy_revenue_currency_review_applied
    AFTER INSERT ON legacy_revenue_currency_reviews
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION require_applied_legacy_revenue_currency_review();
