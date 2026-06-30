-- Cơ hội nhượng quyền: lead capture (mirror consultations). PostgreSQL.
CREATE TABLE IF NOT EXISTS franchise_inquiries (
    id                 SERIAL PRIMARY KEY,
    partner_id         INTEGER       NOT NULL,
    name               VARCHAR(255)  NOT NULL,
    phone              VARCHAR(50)   NOT NULL,
    email              VARCHAR(100),
    province           VARCHAR(120),
    investment_capital VARCHAR(120),
    message            TEXT,
    source             VARCHAR(100),
    status             VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    created_at         TIMESTAMP,
    updated_at         TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_franchise_inquiry_partner
    ON franchise_inquiries (partner_id);
