-- Atomic cooldown for duplicate browser-originated public intake requests.
-- Store only SHA-256 fingerprints; never persist raw email, phone, message, or Turnstile token.
CREATE TABLE IF NOT EXISTS public_intake_fingerprints (
    fingerprint VARCHAR(64) PRIMARY KEY,
    endpoint VARCHAR(40) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_public_intake_fingerprints_expiry
    ON public_intake_fingerprints (expires_at);
