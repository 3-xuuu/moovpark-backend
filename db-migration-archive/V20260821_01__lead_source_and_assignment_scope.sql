-- Separate immutable lead attribution from the branch currently responsible for it.
--
-- Legacy leads.partner_id mixed both meanings. Keep it during the compatibility
-- window, but all new application queries use the explicit columns below.

ALTER TABLE leads
    ADD COLUMN IF NOT EXISTS source_partner_id INTEGER,
    ADD COLUMN IF NOT EXISTS assigned_partner_id INTEGER;

-- Attribution never changes: the legacy owner is the best source-of-truth for
-- existing rows. Operational ownership follows the assignee's branch when one
-- already exists; otherwise the lead remains in its source node's local pool.
UPDATE leads
SET source_partner_id = partner_id
WHERE source_partner_id IS NULL;

UPDATE leads l
SET assigned_partner_id = COALESCE(
        (SELECT s.partner_id FROM staffs s WHERE s.id = l.assigned_staff_id),
        l.partner_id
    )
WHERE assigned_partner_id IS NULL;

ALTER TABLE leads
    ALTER COLUMN source_partner_id SET NOT NULL,
    ALTER COLUMN assigned_partner_id SET NOT NULL;

ALTER TABLE leads
    ADD CONSTRAINT fk_leads_source_partner
        FOREIGN KEY (source_partner_id) REFERENCES partners(id),
    ADD CONSTRAINT fk_leads_assigned_partner
        FOREIGN KEY (assigned_partner_id) REFERENCES partners(id);

CREATE INDEX IF NOT EXISTS idx_leads_source_partner_created
    ON leads (source_partner_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_leads_assigned_partner_staff
    ON leads (assigned_partner_id, assigned_staff_id, updated_at DESC);
