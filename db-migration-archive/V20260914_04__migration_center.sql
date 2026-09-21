-- ============================================================================
-- V20260914_04: Migration Center (docs/MIGRATION_CENTER_PLAN.md đợt B — B1)
--
-- migration_jobs        1 lần chuyển dữ liệu từ file Excel/CSV bất kỳ: sheets_json (header +
--                       dòng mẫu đã dò), mapping_json (cột nguồn → trường MoovOS), tiến độ,
--                       tóm tắt, trạng thái DRAFT→MAPPED→PREVIEWED→RUNNING→DONE|FAILED→ROLLED_BACK.
--                       File nguồn lưu ở storage_path (đĩa app, tự xoá sau 30 ngày).
-- migration_rows        kết quả từng dòng (thay list in-memory — chịu được 50k dòng) + target
--                       đã tạo → nguồn cho rollback/đối soát.
-- migration_mappings    mapping nhớ theo tenant + fingerprint header → file lần 2 cùng cấu trúc
--                       không phải map lại.
-- external_reference_map  khoá idempotency: (tenant, hệ thống nguồn, loại, mã cũ) → bản ghi MoovOS.
--                       Import lại / delta không tạo trùng; rollback theo job.
--
-- WHY bảng riêng thay vì mở rộng import_jobs (đợt A): import_jobs là vết 1 lần commit của
-- luồng import đơn (student/academic/class), không có vòng đời nhiều bước. Trộn 2 thứ vào
-- 1 bảng = cột nào cũng nullable, không ai đọc nổi. import_jobs giữ nguyên.
-- ============================================================================

CREATE TABLE IF NOT EXISTS migration_jobs (
    id               BIGSERIAL PRIMARY KEY,
    root_partner_id  INTEGER      NOT NULL,
    branch_id        INTEGER      NULL,
    actor_user_id    INTEGER      NULL,
    source_system    VARCHAR(100) NULL,
    status           VARCHAR(16)  NOT NULL,
    strict           BOOLEAN      NOT NULL DEFAULT TRUE,
    file_name        VARCHAR(255) NULL,
    file_sha256      VARCHAR(64)  NULL,
    storage_path     VARCHAR(500) NULL,
    sheets_json      TEXT         NULL,
    mapping_json     TEXT         NULL,
    summary_json     TEXT         NULL,
    progress_done    INTEGER      NOT NULL DEFAULT 0,
    progress_total   INTEGER      NOT NULL DEFAULT 0,
    error_message    TEXT         NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    started_at       TIMESTAMP    NULL,
    finished_at      TIMESTAMP    NULL,
    rolled_back_at   TIMESTAMP    NULL,
    CONSTRAINT ck_migration_jobs_status CHECK (status IN
        ('DRAFT', 'MAPPED', 'PREVIEWED', 'RUNNING', 'DONE', 'FAILED', 'ROLLED_BACK'))
);
CREATE INDEX IF NOT EXISTS ix_migration_jobs_partner_created ON migration_jobs(root_partner_id, created_at DESC);

CREATE TABLE IF NOT EXISTS migration_rows (
    id           BIGSERIAL PRIMARY KEY,
    job_id       BIGINT       NOT NULL REFERENCES migration_jobs(id) ON DELETE CASCADE,
    phase        VARCHAR(10)  NOT NULL,
    sheet        VARCHAR(255) NULL,
    row_no       INTEGER      NOT NULL,
    entity_type  VARCHAR(20)  NOT NULL,
    status       VARCHAR(12)  NOT NULL,
    name         VARCHAR(255) NULL,
    message      TEXT         NULL,
    target_type  VARCHAR(20)  NULL,
    target_id    INTEGER      NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_migration_rows_phase  CHECK (phase IN ('PREVIEW', 'COMMIT')),
    CONSTRAINT ck_migration_rows_status CHECK (status IN ('CREATE', 'LINK', 'DUPLICATE', 'ERROR', 'SKIPPED'))
);
CREATE INDEX IF NOT EXISTS ix_migration_rows_job_phase ON migration_rows(job_id, phase, status);
CREATE INDEX IF NOT EXISTS ix_migration_rows_job_target ON migration_rows(job_id, target_type, target_id);

CREATE TABLE IF NOT EXISTS migration_mappings (
    id                  BIGSERIAL PRIMARY KEY,
    root_partner_id     INTEGER      NOT NULL,
    header_fingerprint  VARCHAR(64)  NOT NULL,
    source_system       VARCHAR(100) NULL,
    mapping_json        TEXT         NOT NULL,
    last_used_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_migration_mappings UNIQUE (root_partner_id, header_fingerprint)
);

CREATE TABLE IF NOT EXISTS external_reference_map (
    id               BIGSERIAL PRIMARY KEY,
    root_partner_id  INTEGER      NOT NULL,
    source_system    VARCHAR(100) NOT NULL,
    entity_type      VARCHAR(20)  NOT NULL,
    external_id      VARCHAR(200) NOT NULL,
    target_type      VARCHAR(20)  NOT NULL,
    target_id        INTEGER      NOT NULL,
    job_id           BIGINT       NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_external_reference UNIQUE (root_partner_id, source_system, entity_type, external_id)
);
CREATE INDEX IF NOT EXISTS ix_external_reference_job ON external_reference_map(job_id);
