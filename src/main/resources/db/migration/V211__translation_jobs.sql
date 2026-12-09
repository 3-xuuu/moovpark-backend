-- Dich AI theo yeu cau: khong con auto-dich luc luu; tenant bam ngon ngu nao thi dich ngon ngu do (job chay nen).
-- translated_hashes = {lang: sha256(sourceLang \0 sourceText)} tai thoi diem ban dich cua lang do duoc tao,
--   de biet ngon ngu nao LOI THOI khi ban goc da doi (ban dich cu van hien tren trang public toi khi dich lai).
-- translation_jobs: 1 dong / lan bam. partner_id NULL = noi dung he thong (Academy, goi dich vu).
--   target_lang NULL = moi ngon ngu dich cua pham vi (dung khi admin bam "Dich lai" mot hang o trang duyet);
--   entity_* NULL = ca site. Toi da 1 job dang chay moi pham vi: hai job cung ghi read-modify-write len cung cot *_i18n se mat ban dich cua nhau.
-- So V211 lay sau V210; kiem flyway_schema_history tren prod truoc khi merge.

ALTER TABLE translation_reviews ADD COLUMN translated_hashes TEXT;

CREATE TABLE translation_jobs (
    id            SERIAL PRIMARY KEY,
    partner_id    INT,
    target_lang   VARCHAR(8),
    entity_type   VARCHAR(40),
    entity_id     INT,
    field_name    VARCHAR(100),
    status        VARCHAR(12) NOT NULL DEFAULT 'QUEUED' CHECK (status IN ('QUEUED', 'RUNNING', 'DONE', 'PARTIAL', 'FAILED')),
    total         INT NOT NULL DEFAULT 0,
    done          INT NOT NULL DEFAULT 0,
    failed        INT NOT NULL DEFAULT 0,
    created_by    INT,
    finished_at   TIMESTAMP,
    error         TEXT,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP
);

CREATE UNIQUE INDEX ux_translation_jobs_active ON translation_jobs ((COALESCE(partner_id, 0))) WHERE status IN ('QUEUED', 'RUNNING');
CREATE INDEX idx_translation_jobs_partner ON translation_jobs (partner_id, created_at DESC);
