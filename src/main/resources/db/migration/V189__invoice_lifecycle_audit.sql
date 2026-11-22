-- TC-E-03: an invoice cancel stores why, a VAT reissue keeps the number it replaces, and every
-- cancel / reissue / approve / email action leaves a before/after row (the request log alone has no state).
ALTER TABLE invoices ADD COLUMN cancel_reason VARCHAR(500);
ALTER TABLE invoices ADD COLUMN cancelled_at TIMESTAMP;
ALTER TABLE invoices ADD COLUMN cancelled_by INTEGER REFERENCES users(id);
ALTER TABLE invoices ADD COLUMN einvoice_replaces_number VARCHAR(100);

CREATE TABLE invoice_events (
    id BIGSERIAL PRIMARY KEY,
    invoice_id INTEGER NOT NULL REFERENCES invoices(id),
    action VARCHAR(30) NOT NULL CHECK (action IN ('CANCEL', 'VAT_APPROVE', 'VAT_REISSUE', 'EMAIL_SENT')),
    actor_user_id INTEGER REFERENCES users(id),
    reason VARCHAR(500),
    before_state VARCHAR(200),
    after_state VARCHAR(200),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_invoice_events_invoice ON invoice_events (invoice_id, created_at);

CREATE FUNCTION forbid_invoice_event_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Invoice events are append-only' USING ERRCODE = '23514';
END;
$$;
CREATE TRIGGER invoice_events_append_only
    BEFORE UPDATE OR DELETE ON invoice_events
    FOR EACH ROW EXECUTE FUNCTION forbid_invoice_event_mutation();
