-- Chữ ký điện tử học bạ: chuỗi ký đang làm việc và snapshot bất biến trên từng revision.
ALTER TABLE period_reports
    ADD COLUMN signature_chain TEXT NOT NULL DEFAULT '[]';

ALTER TABLE report_revisions
    ADD COLUMN signature_chain   TEXT NOT NULL DEFAULT '[]',
    ADD COLUMN layout_snapshot   TEXT,
    ADD COLUMN content_hash      VARCHAR(64),
    ADD COLUMN verification_code VARCHAR(36);

CREATE UNIQUE INDEX uq_report_revisions_verification_code
    ON report_revisions(verification_code) WHERE verification_code IS NOT NULL;
