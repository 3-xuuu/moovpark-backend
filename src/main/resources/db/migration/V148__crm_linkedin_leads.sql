-- Phase E5: LinkedIn Lead Gen vao CRM. Chi noi CHECK nguon; khong them bang.
-- So V148 lay sau V147; kiem flyway_schema_history tren prod truoc khi merge.

ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
    CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND', 'META_LEAD', 'LINKEDIN_LEAD'));

-- Rollback (chay TAY truoc khi ha code):
--   UPDATE crm_contacts SET source = 'MANUAL' WHERE source = 'LINKEDIN_LEAD';
--   ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
--   ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
--       CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND', 'META_LEAD'));
