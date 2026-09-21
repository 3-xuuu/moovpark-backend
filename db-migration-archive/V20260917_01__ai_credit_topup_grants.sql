ALTER TABLE invoice_subscriptions DROP CONSTRAINT IF EXISTS ck_invoice_sub_purchase_type;
ALTER TABLE invoice_subscriptions ADD CONSTRAINT ck_invoice_sub_purchase_type
    CHECK (purchase_type IN ('UPGRADE', 'TOP_UP', 'TOP_UP_STUDENT', 'AI_ADDON', 'AI_CREDIT_PACK'));

CREATE TABLE ai_credit_topup_grants (
    id SERIAL PRIMARY KEY,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    invoice_id INTEGER NOT NULL REFERENCES invoice_subscriptions(id),
    pack_code VARCHAR(30) NOT NULL,
    granted_credits INTEGER NOT NULL CHECK (granted_credits > 0),
    remaining_credits INTEGER NOT NULL CHECK (remaining_credits >= 0 AND remaining_credits <= granted_credits),
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ai_credit_topup_invoice UNIQUE (invoice_id),
    CONSTRAINT ai_credit_topup_pack_check
        CHECK (pack_code IN ('AI_PACK_1K', 'AI_PACK_5K', 'AI_PACK_20K', 'AI_PACK_50K'))
);

CREATE INDEX idx_ai_credit_topup_fifo
    ON ai_credit_topup_grants(root_partner_id, expires_at, id)
    WHERE remaining_credits > 0;
