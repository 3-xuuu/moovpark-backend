-- Invoice fields for Guest Orders (walk-in ticket confirm)
ALTER TABLE guest_orders
    ADD COLUMN invoice_requested BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN company_name      VARCHAR(255),
    ADD COLUMN tax_code          VARCHAR(50),
    ADD COLUMN invoice_address   VARCHAR(500),
    ADD COLUMN invoice_email     VARCHAR(255);

-- Invoice fields for Event Registrations (paid event approve)
ALTER TABLE event_registrations
    ADD COLUMN invoice_requested BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN company_name      VARCHAR(255),
    ADD COLUMN tax_code          VARCHAR(50),
    ADD COLUMN invoice_address   VARCHAR(500),
    ADD COLUMN invoice_email     VARCHAR(255);
