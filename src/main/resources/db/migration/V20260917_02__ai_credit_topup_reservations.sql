CREATE TABLE ai_credit_topup_reservations (
    id SERIAL PRIMARY KEY,
    reference_key VARCHAR(100) NOT NULL,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    reserved_credits INTEGER NOT NULL CHECK (reserved_credits > 0),
    used_credits INTEGER NOT NULL DEFAULT 0 CHECK (used_credits >= 0),
    allocations_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'SETTLED', 'RELEASED')),
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ai_topup_reservation_ref UNIQUE(reference_key)
);
CREATE INDEX idx_ai_topup_reservation_expiry
    ON ai_credit_topup_reservations(root_partner_id, expires_at) WHERE status = 'ACTIVE';
