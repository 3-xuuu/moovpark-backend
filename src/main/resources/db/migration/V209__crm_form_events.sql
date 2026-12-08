-- Phase F2: form su kien (so cho, danh sach cho, ve QR, email .ics, nhac truoc gio, check-in).
-- Gio su kien la TIMESTAMPTZ (mot thoi diem tuyet doi, chay qua nhieu nuoc; .ics can UTC). Cac moc noi bo CRM giu TIMESTAMP.
-- reminder_offsets_min la chuoi cac so phut cach nhau dau phay (mac dinh 1 ngay va 1 gio truoc gio bat dau).
-- So V209 lay sau V208; kiem flyway_schema_history tren prod truoc khi merge.

ALTER TABLE crm_forms
    ADD COLUMN event_starts_at       TIMESTAMPTZ,
    ADD COLUMN event_ends_at         TIMESTAMPTZ,
    ADD COLUMN event_timezone        VARCHAR(40),
    ADD COLUMN event_location        VARCHAR(300),
    ADD COLUMN event_online_url      VARCHAR(500),
    ADD COLUMN capacity              INT CHECK (capacity > 0),
    ADD COLUMN waitlist_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN reminder_offsets_min  VARCHAR(40) NOT NULL DEFAULT '1440,60',
    ADD CONSTRAINT crm_forms_event_chk CHECK (kind <> 'EVENT' OR (event_starts_at IS NOT NULL AND event_timezone IS NOT NULL)),
    ADD CONSTRAINT crm_forms_event_time_chk CHECK (event_ends_at IS NULL OR event_starts_at IS NULL OR event_ends_at > event_starts_at);

ALTER TABLE crm_form_submissions
    ADD COLUMN status                VARCHAR(20) CHECK (status IN ('REGISTERED', 'WAITLISTED', 'CANCELLED', 'ATTENDED')),
    ADD COLUMN ticket_token          VARCHAR(64) UNIQUE,
    ADD COLUMN ticket_code           VARCHAR(12),
    ADD COLUMN confirmation_sent_at  TIMESTAMP,
    ADD COLUMN promoted_at           TIMESTAMP,
    ADD COLUMN cancelled_at          TIMESTAMP,
    ADD COLUMN cancelled_by          VARCHAR(10),
    ADD COLUMN checked_in_at         TIMESTAMP,
    ADD COLUMN checked_in_by         INT;

-- Ma ngan de go tay o cua; duy nhat trong mot form.
CREATE UNIQUE INDEX ux_crm_form_sub_code ON crm_form_submissions (form_id, ticket_code) WHERE ticket_code IS NOT NULL;
-- Mot khach chi co mot ve dang hieu luc trong mot form su kien. Form thuong (status NULL) khong bi rang buoc.
CREATE UNIQUE INDEX ux_crm_form_sub_active ON crm_form_submissions (form_id, contact_id)
    WHERE status IN ('REGISTERED', 'WAITLISTED', 'ATTENDED');
-- Don nguoi cho lau nhat len truoc.
CREATE INDEX ix_crm_form_sub_wait ON crm_form_submissions (form_id, submitted_at, id) WHERE status = 'WAITLISTED';

-- Moi (ve, moc nhac) mot dong: INSERT ... ON CONFLICT DO NOTHING la cach chiem luot gui, chay hai lan van chi gui mot thu.
CREATE TABLE crm_form_reminders_sent (
    submission_id BIGINT    NOT NULL REFERENCES crm_form_submissions (id) ON DELETE CASCADE,
    offset_min    INT       NOT NULL,
    sent_at       TIMESTAMP NOT NULL DEFAULT now(),
    PRIMARY KEY (submission_id, offset_min)
);

-- Rollback (chay TAY truoc khi ha code):
--   DROP TABLE crm_form_reminders_sent;
--   DROP INDEX ix_crm_form_sub_wait; DROP INDEX ux_crm_form_sub_active; DROP INDEX ux_crm_form_sub_code;
--   ALTER TABLE crm_form_submissions DROP COLUMN status, DROP COLUMN ticket_token, DROP COLUMN ticket_code, DROP COLUMN confirmation_sent_at,
--       DROP COLUMN promoted_at, DROP COLUMN cancelled_at, DROP COLUMN cancelled_by, DROP COLUMN checked_in_at, DROP COLUMN checked_in_by;
--   ALTER TABLE crm_forms DROP CONSTRAINT crm_forms_event_time_chk, DROP CONSTRAINT crm_forms_event_chk, DROP COLUMN event_starts_at,
--       DROP COLUMN event_ends_at, DROP COLUMN event_timezone, DROP COLUMN event_location, DROP COLUMN event_online_url,
--       DROP COLUMN capacity, DROP COLUMN waitlist_enabled, DROP COLUMN reminder_offsets_min;
