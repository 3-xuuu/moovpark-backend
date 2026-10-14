-- V68 — Layout học bạ dạng khối (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f, H3).
--
-- Layout quyết định phiếu kỳ in ra thế nào: khổ giấy, chiều chữ, màu / logo, danh sách khối (tiêu đề, thông tin học viên, bảng điểm,
-- xếp loại, nhận xét, trường tuỳ biến, chữ ký, chữ tĩnh…), ngôn ngữ chính + phụ (song ngữ). Có phiên bản như khung đánh giá: bản
-- PUBLISHED bất biến, sửa = tạo phiên bản mới. Mỗi trung tâm mẹ có tối đa MỘT layout đang PUBLISHED; chưa có thì phiếu in bằng bộ
-- dựng cũ (theo mẫu ReportTemplate). status: DRAFT | PUBLISHED | ARCHIVED.
CREATE TABLE report_layouts (
    id                   SERIAL PRIMARY KEY,
    root_tenant_id       INTEGER      NOT NULL REFERENCES partners(id),
    lineage_id           UUID         NOT NULL,
    version              INTEGER      NOT NULL DEFAULT 1,
    status               VARCHAR(10)  NOT NULL DEFAULT 'DRAFT',
    name                 VARCHAR(120) NOT NULL,
    layout               TEXT         NOT NULL,
    created_by_user_id   INTEGER,
    published_by_user_id INTEGER,
    published_at         TIMESTAMP,
    created_at           TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_report_layouts_version UNIQUE (lineage_id, version),
    CONSTRAINT ck_report_layouts_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);
CREATE UNIQUE INDEX uq_report_layouts_published ON report_layouts(root_tenant_id) WHERE status = 'PUBLISHED';
CREATE INDEX idx_report_layouts_root ON report_layouts(root_tenant_id, lineage_id, version DESC);
