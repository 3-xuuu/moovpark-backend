-- Phase F1: form cong khai do marketing tao trong CRM (moovpark.com/f/<slug>); cau tra loi vao thang CRM.
-- fields la JSON dang TEXT (cung kieu crm_events.payload). answers MA HOA o tang ung dung (EncryptedStringConverter) vi
-- chua chinh email/SDT nguoi dien. KHONG luu IP nguoi dien.
-- So V208 lay sau V207; kiem flyway_schema_history tren prod truoc khi merge.

CREATE TABLE crm_forms (
    id                   SERIAL PRIMARY KEY,
    slug                 VARCHAR(80)  NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    kind                 VARCHAR(20)  NOT NULL DEFAULT 'GENERIC' CHECK (kind IN ('GENERIC', 'EVENT')),
    status               VARCHAR(20)  NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED', 'ARCHIVED')),
    locale               VARCHAR(5)   NOT NULL DEFAULT 'en',
    title                VARCHAR(200) NOT NULL,
    description          TEXT,
    fields               TEXT         NOT NULL DEFAULT '[]',
    fields_version       INT          NOT NULL DEFAULT 1,
    identity_rule        VARCHAR(20)  NOT NULL DEFAULT 'EMAIL_OR_PHONE' CHECK (identity_rule IN ('EMAIL_OR_PHONE', 'EMAIL_REQUIRED')),
    default_country      VARCHAR(2),
    inbox_item           BOOLEAN      NOT NULL DEFAULT TRUE,
    success_message      TEXT,
    success_redirect_url VARCHAR(500),
    closes_at            TIMESTAMP,
    max_responses        INT CHECK (max_responses > 0),
    one_per_email        BOOLEAN      NOT NULL DEFAULT FALSE,
    receipt_enabled      BOOLEAN      NOT NULL DEFAULT FALSE,
    receipt_subject      VARCHAR(200),
    receipt_body         TEXT,
    published_at         TIMESTAMP,
    created_by           INT,
    updated_by           INT,
    created_at           TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at           TIMESTAMP    NOT NULL DEFAULT now(),
    version              BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE crm_form_tags (
    form_id INT         NOT NULL REFERENCES crm_forms (id) ON DELETE CASCADE,
    tag     VARCHAR(60) NOT NULL,
    PRIMARY KEY (form_id, tag)
);

CREATE TABLE crm_form_notify_users (
    form_id INT NOT NULL REFERENCES crm_forms (id) ON DELETE CASCADE,
    user_id INT NOT NULL,
    PRIMARY KEY (form_id, user_id)
);

CREATE TABLE crm_form_submissions (
    id               BIGSERIAL PRIMARY KEY,
    form_id          INT         NOT NULL REFERENCES crm_forms (id),
    contact_id       INT         NOT NULL REFERENCES crm_contacts (id),
    message_id       INT,
    idempotency_key  VARCHAR(64) NOT NULL,
    fields_version   INT         NOT NULL,
    answers          TEXT        NOT NULL,
    consent_checked  BOOLEAN     NOT NULL DEFAULT FALSE,
    utm              TEXT,
    referrer         VARCHAR(500),
    submitted_at     TIMESTAMP   NOT NULL DEFAULT now(),
    erased_at        TIMESTAMP,
    UNIQUE (form_id, idempotency_key)
);
CREATE INDEX ix_crm_form_sub_form ON crm_form_submissions (form_id, submitted_at DESC, id DESC);
CREATE INDEX ix_crm_form_sub_contact ON crm_form_submissions (contact_id);

ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
    CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND', 'META_LEAD', 'LINKEDIN_LEAD', 'FORM'));

-- Rollback (chay TAY truoc khi ha code):
--   UPDATE crm_contacts SET source = 'MANUAL' WHERE source = 'FORM';
--   ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
--   ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
--       CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND', 'META_LEAD', 'LINKEDIN_LEAD'));
--   DROP TABLE crm_form_submissions; DROP TABLE crm_form_notify_users; DROP TABLE crm_form_tags; DROP TABLE crm_forms;
