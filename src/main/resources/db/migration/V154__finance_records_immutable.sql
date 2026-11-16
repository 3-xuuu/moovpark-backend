-- Sổ cái doanh thu là append-only; hoá đơn đã xác nhận không đổi số tiền và không bị xoá.
-- Sửa sai bằng bút toán đảo (revenue_ledger.reverses_entry_id) hoặc hoá đơn điều chỉnh, không sửa/xoá dòng cũ.
-- Trước đây chỉ có trigger bất biến cho TIỀN TỆ: UPDATE gross_amount hay DELETE dòng sổ cái đều thành công (TC-E-20).
-- Không chặn: currency_code (trigger riêng, có ngoại lệ duyệt tiền tệ cũ V114), note, updated_at.

CREATE FUNCTION forbid_revenue_ledger_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Revenue ledger rows are append-only; post a reversal entry instead' USING ERRCODE = '23514';
    END IF;
    IF NEW.gross_amount IS DISTINCT FROM OLD.gross_amount
       OR NEW.cash_movement_amount IS DISTINCT FROM OLD.cash_movement_amount
       OR NEW.commission_rate IS DISTINCT FROM OLD.commission_rate
       OR NEW.zone_net IS DISTINCT FROM OLD.zone_net
       OR NEW.complex_net IS DISTINCT FROM OLD.complex_net
       OR NEW.complex_id IS DISTINCT FROM OLD.complex_id
       OR NEW.source_type IS DISTINCT FROM OLD.source_type
       OR NEW.source_ref_id IS DISTINCT FROM OLD.source_ref_id
       OR NEW.reverses_entry_id IS DISTINCT FROM OLD.reverses_entry_id
       OR NEW.occurred_at IS DISTINCT FROM OLD.occurred_at THEN
        RAISE EXCEPTION 'Revenue ledger rows are append-only; post a reversal entry instead' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER revenue_ledger_append_only
    BEFORE UPDATE OR DELETE ON revenue_ledger
    FOR EACH ROW EXECUTE FUNCTION forbid_revenue_ledger_mutation();

CREATE FUNCTION forbid_confirmed_invoice_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status IS DISTINCT FROM 'CONFIRMED' THEN
        IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
        RETURN NEW;
    END IF;
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Confirmed invoices cannot be deleted' USING ERRCODE = '23514';
    END IF;
    IF NEW.amount IS DISTINCT FROM OLD.amount THEN
        RAISE EXCEPTION 'Confirmed invoice amount is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER invoice_confirmed_immutable
    BEFORE UPDATE OR DELETE ON invoices
    FOR EACH ROW EXECUTE FUNCTION forbid_confirmed_invoice_mutation();
