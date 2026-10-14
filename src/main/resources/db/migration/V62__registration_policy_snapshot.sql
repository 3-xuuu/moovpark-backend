-- H3/L1: freeze the effective academic policy and generated terms on each registration.
ALTER TABLE registration_requests
    ADD COLUMN policy_snapshot JSONB,
    ADD COLUMN policy_source_ids JSONB,
    ADD COLUMN terms_version VARCHAR(64),
    ADD COLUMN terms_snapshot JSONB,
    ADD COLUMN terms_accepted_at TIMESTAMP,
    ADD COLUMN terms_accepted_by INTEGER;

CREATE INDEX idx_registration_requests_terms_version
    ON registration_requests(terms_version);
