-- V55 — Khung đánh giá tuỳ biến (docs/HOC_BA_DIEN_TU_PLAN.md H2, §3.5, §4.2).
--
-- Cả khung (thang, bảng quy đổi, cây mục, cột điểm, làm tròn, xếp loại) là MỘT tài liệu JSON trong cột definition, không chia
-- chín bảng như phác thảo §4.2: khung luôn được nạp nguyên cây, bản đã công bố không bao giờ sửa, và xuất / nhập / gói quốc gia
-- đều là JSON. Phiên bản đã công bố bất biến (luật 10); sửa = tạo phiên bản mới cùng lineage_id.
--
-- status: DRAFT (sửa được) | PUBLISHED (bất biến, dùng cho kỳ mới) | ARCHIVED (bị phiên bản công bố sau thay; phiếu cũ vẫn tham chiếu).
CREATE TABLE assessment_frameworks (
    id                   SERIAL PRIMARY KEY,
    root_tenant_id       INTEGER      NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    lineage_id           UUID         NOT NULL,
    version              INTEGER      NOT NULL,
    status               VARCHAR(12)  NOT NULL DEFAULT 'DRAFT',
    name                 VARCHAR(200) NOT NULL,
    pack_key             VARCHAR(64),
    course_id            INTEGER      REFERENCES courses(id) ON DELETE SET NULL,
    definition           TEXT         NOT NULL,
    published_at         TIMESTAMP,
    published_by_user_id INTEGER,
    created_by_user_id   INTEGER,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           TIMESTAMP,
    CONSTRAINT ck_assessment_frameworks_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT ck_assessment_frameworks_version CHECK (version >= 1),
    CONSTRAINT uq_assessment_frameworks_version UNIQUE (lineage_id, version)
);
CREATE INDEX idx_assessment_frameworks_tenant ON assessment_frameworks(root_tenant_id, status);
CREATE INDEX idx_assessment_frameworks_course ON assessment_frameworks(course_id) WHERE course_id IS NOT NULL;
