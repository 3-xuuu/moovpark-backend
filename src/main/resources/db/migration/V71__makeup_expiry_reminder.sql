ALTER TABLE makeup_rights
    ADD COLUMN expiry_reminded_at TIMESTAMP;

CREATE INDEX idx_makeup_rights_expiry_reminder
    ON makeup_rights (expires_on, status)
    WHERE expiry_reminded_at IS NULL;
