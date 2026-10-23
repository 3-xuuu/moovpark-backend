-- C11 foundation: preserve source currency without relabelling unknown history.
-- Nullable intentionally: current partner country is not historical evidence.
ALTER TABLE invoices ADD COLUMN currency_code VARCHAR(3);
ALTER TABLE revenue_ledger ADD COLUMN currency_code VARCHAR(3);

ALTER TABLE invoices ADD CONSTRAINT ck_invoice_currency_code
    CHECK (currency_code IS NULL OR currency_code COLLATE "C" ~ '^[A-Z]{3}$');
ALTER TABLE revenue_ledger ADD CONSTRAINT ck_revenue_currency_code
    CHECK (currency_code IS NULL OR currency_code COLLATE "C" ~ '^[A-Z]{3}$');

CREATE FUNCTION preserve_transaction_currency() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.currency_code IS DISTINCT FROM OLD.currency_code THEN
        RAISE EXCEPTION 'Transaction currency is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER invoice_currency_immutable
    BEFORE UPDATE ON invoices
    FOR EACH ROW EXECUTE FUNCTION preserve_transaction_currency();
CREATE TRIGGER revenue_currency_immutable
    BEFORE UPDATE ON revenue_ledger
    FOR EACH ROW EXECUTE FUNCTION preserve_transaction_currency();

CREATE FUNCTION check_revenue_adjustment_currency() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.gross_amount < 0 AND NEW.reverses_entry_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM revenue_ledger original
        WHERE original.id = NEW.reverses_entry_id
          AND original.currency_code IS DISTINCT FROM NEW.currency_code
    ) THEN
        RAISE EXCEPTION 'Revenue adjustment currency must match its original' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER revenue_adjustment_currency
    BEFORE INSERT OR UPDATE ON revenue_ledger
    FOR EACH ROW EXECUTE FUNCTION check_revenue_adjustment_currency();
