CREATE TABLE IF NOT EXISTS portal_support_requests (
    id SERIAL PRIMARY KEY,
    investment_id INTEGER REFERENCES investments(id) ON DELETE SET NULL,
    email TEXT,
    full_name TEXT,
    subject VARCHAR(200) NOT NULL,
    category VARCHAR(40),
    message TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP NOT NULL DEFAULT now(),
    resolved_at TIMESTAMP,
    resolved_by_user_id INTEGER
);
CREATE INDEX IF NOT EXISTS idx_portal_support_status_created ON portal_support_requests(status, created_at DESC);
