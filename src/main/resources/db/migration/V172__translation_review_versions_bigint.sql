-- TC-F-10 follow-up: entity uses Long id, keep the audit table 64-bit on
-- installations that already applied V170 with serial.
ALTER TABLE translation_review_versions ALTER COLUMN id TYPE bigint;
ALTER SEQUENCE IF EXISTS translation_review_versions_id_seq AS bigint;
