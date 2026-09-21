-- Ma hoa lien he tren form public: leads.parent_phone/parent_email (dedupe lead
-- exact-match -> hash), event_registrations.customer_phone/customer_email (search
-- LIKE -> hash + tail nhu parents.phone), franchise_inquiries / employer_inquiries /
-- testimonials (khong tra cuu -> chi ma hoa). Backfill boi PiiIndexBackfill.
-- GOTCHA ddl-auto=update: kieu TEXT phai khai tren entity, xem V20260911_03.
ALTER TABLE leads ADD COLUMN IF NOT EXISTS parent_phone_hash VARCHAR(64);
ALTER TABLE leads ADD COLUMN IF NOT EXISTS parent_email_hash VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_leads_parent_phone_hash ON leads (parent_phone_hash);
CREATE INDEX IF NOT EXISTS idx_leads_parent_email_hash ON leads (parent_email_hash);

ALTER TABLE event_registrations ADD COLUMN IF NOT EXISTS customer_phone_hash VARCHAR(64);
ALTER TABLE event_registrations ADD COLUMN IF NOT EXISTS customer_phone_tail VARCHAR(8);
ALTER TABLE event_registrations ADD COLUMN IF NOT EXISTS customer_email_hash VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_event_registrations_phone_hash ON event_registrations (customer_phone_hash);
CREATE INDEX IF NOT EXISTS idx_event_registrations_phone_tail ON event_registrations (customer_phone_tail);
CREATE INDEX IF NOT EXISTS idx_event_registrations_email_hash ON event_registrations (customer_email_hash);

ALTER TABLE leads               ALTER COLUMN parent_phone TYPE TEXT, ALTER COLUMN parent_email TYPE TEXT;
ALTER TABLE event_registrations ALTER COLUMN customer_phone TYPE TEXT, ALTER COLUMN customer_email TYPE TEXT;
ALTER TABLE franchise_inquiries ALTER COLUMN phone TYPE TEXT, ALTER COLUMN email TYPE TEXT;
ALTER TABLE employer_inquiries  ALTER COLUMN email TYPE TEXT, ALTER COLUMN phone TYPE TEXT;
ALTER TABLE testimonials        ALTER COLUMN customer_email TYPE TEXT;
