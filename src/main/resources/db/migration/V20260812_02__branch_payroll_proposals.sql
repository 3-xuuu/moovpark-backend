CREATE TABLE IF NOT EXISTS branch_payroll_proposals (
    id SERIAL PRIMARY KEY,
    root_partner_id INTEGER NOT NULL REFERENCES partners(id),
    branch_id INTEGER NOT NULL REFERENCES partners(id),
    -- Entity Staff maps to the plural table `staffs` (@Table(name = "staffs")).
    -- Using `staff` here makes Flyway fail before Hibernate can start.
    staff_id INTEGER NOT NULL REFERENCES staffs(id),
    period DATE NOT NULL,
    item_type VARCHAR(20) NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    label VARCHAR(200),
    note VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_by INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by INTEGER,
    reviewed_at TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_branch_payroll_proposals_root_status
    ON branch_payroll_proposals(root_partner_id, status);
