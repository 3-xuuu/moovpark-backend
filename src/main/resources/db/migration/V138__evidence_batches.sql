-- Phase 1 evidence workspace: one batch per root/period/type, small files stored
-- in the database so deployment needs no extra storage dependency.
CREATE TABLE evidence_batches (
    id SERIAL PRIMARY KEY,
    root_id INTEGER NOT NULL REFERENCES partners(id),
    period VARCHAR(7) NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
    type VARCHAR(30) NOT NULL CHECK (type IN ('CREDIT','CURRENCY','CLOSED_CASH','ORPHAN_REVERSAL')),
    note VARCHAR(500),
    status VARCHAR(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
    created_by INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE evidence_files (
    id SERIAL PRIMARY KEY,
    batch_id INTEGER NOT NULL REFERENCES evidence_batches(id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(120) NOT NULL,
    size_bytes INTEGER NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 5242880),
    checksum_sha256 VARCHAR(64) NOT NULL,
    content BYTEA NOT NULL,
    uploaded_by INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE evidence_links (
    id SERIAL PRIMARY KEY,
    batch_id INTEGER NOT NULL REFERENCES evidence_batches(id) ON DELETE CASCADE,
    source_type VARCHAR(40) NOT NULL,
    source_ref_id INTEGER NOT NULL,
    amount NUMERIC(18,2),
    currency_code VARCHAR(3),
    status VARCHAR(12) NOT NULL DEFAULT 'SUGGESTED' CHECK (status IN ('SUGGESTED','CONFIRMED','REJECTED')),
    note VARCHAR(500),
    created_by INTEGER NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_evidence_batches_root ON evidence_batches(root_id, period, type);
CREATE INDEX idx_evidence_files_batch ON evidence_files(batch_id);
CREATE INDEX idx_evidence_links_batch ON evidence_links(batch_id, source_type, source_ref_id);
