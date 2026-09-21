ALTER TABLE attachments DROP CONSTRAINT IF EXISTS attachments_attachable_type_check;
ALTER TABLE attachments ADD CONSTRAINT attachments_attachable_type_check CHECK (attachable_type IN ('ASSIGNMENT', 'SUBMISSION', 'LESSON', 'ESTIMATE', 'TRAINING_MATERIAL'));
