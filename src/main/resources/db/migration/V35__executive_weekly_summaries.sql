CREATE TABLE executive_weekly_summaries (
    id BIGSERIAL PRIMARY KEY,
    root_tenant_id INTEGER NOT NULL REFERENCES partners(id),
    week_start DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    bullets_json TEXT,
    model VARCHAR(120),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_executive_weekly_summary UNIQUE (root_tenant_id, week_start)
);
