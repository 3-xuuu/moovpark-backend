-- Shared fixed-window counters for public intake rate limits, used when more than one backend
-- instance runs (app.rate-limit.store=database). The bucket column holds a SHA-256 of the key,
-- so raw IP addresses and tenant slugs are never stored.
CREATE TABLE IF NOT EXISTS public_intake_rate_counters (
    bucket VARCHAR(64) PRIMARY KEY,
    window_started_at TIMESTAMPTZ NOT NULL,
    hits INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_public_intake_rate_counters_window
    ON public_intake_rate_counters (window_started_at);
