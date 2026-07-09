-- Sales lead pipeline (school-web Phase 2). Prospective parents from first
-- enquiry to enrollment. Mirrors franchise_inquiries but adds stage tracking,
-- SALES attribution, and a stage-event audit for KPI (response time / funnel).
-- PostgreSQL.

CREATE TABLE IF NOT EXISTS leads (
    id                   SERIAL PRIMARY KEY,
    partner_id           INTEGER       NOT NULL,
    -- Branch delegation scope (zone). NULL = root tenant.
    branch_id            INTEGER,
    -- SALES staff who owns this lead. NULL = unassigned (fresh public intake).
    assigned_staff_id    INTEGER,
    parent_name          VARCHAR(255)  NOT NULL,
    parent_phone         VARCHAR(50),
    parent_email         VARCHAR(100),
    child_name           VARCHAR(255),
    -- LeadSource enum (WEB_FORM / FANPAGE / ZALO / HOTLINE / WALK_IN / MANUAL / OTHER).
    source               VARCHAR(30)   NOT NULL DEFAULT 'MANUAL',
    -- LeadStage enum (NEW / CONTACTED / CONSULTED / TRIAL / WON / LOST).
    stage                VARCHAR(30)   NOT NULL DEFAULT 'NEW',
    -- Expected / realised deal value. Snapshotted at WON so later price changes
    -- do not shift historical KPI.
    expected_value       NUMERIC(14,2) NOT NULL DEFAULT 0,
    note                 TEXT,
    -- Linked Student once WON (nullable; enrollment flow sets it).
    converted_student_id INTEGER,
    created_at           TIMESTAMP,
    updated_at           TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_lead_partner_stage ON leads (partner_id, stage);
CREATE INDEX IF NOT EXISTS idx_lead_assigned_staff ON leads (assigned_staff_id);

-- Stage-transition audit → source for reaction-time and funnel KPI.
CREATE TABLE IF NOT EXISTS lead_stage_events (
    id             SERIAL PRIMARY KEY,
    lead_id        INTEGER      NOT NULL REFERENCES leads (id) ON DELETE CASCADE,
    from_stage     VARCHAR(30),
    to_stage       VARCHAR(30)  NOT NULL,
    -- Staff who performed the transition (NULL for public/system events).
    actor_staff_id INTEGER,
    created_at     TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_lead_stage_event_lead ON lead_stage_events (lead_id);

-- Per-school webhook token for public intake from fanpage / Zalo (signature check).
ALTER TABLE partners ADD COLUMN IF NOT EXISTS intake_token VARCHAR(64);
