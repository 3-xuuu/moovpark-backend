-- V57 — "Đã xem" của phụ huynh trên học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H4, §3.6, §3.7g).
--
-- Gắn với BẢN phát hành (revision_no), không chỉ phiếu: đính chính xong và duyệt lại thì bản mới cần được xác nhận lại.
-- Mỗi phụ huynh một dòng cho mỗi bản; xác nhận hai lần không tạo dòng thứ hai.
CREATE TABLE report_acknowledgements (
    id              SERIAL PRIMARY KEY,
    report_id       INTEGER   NOT NULL REFERENCES period_reports(id) ON DELETE CASCADE,
    revision_no     INTEGER   NOT NULL,
    parent_id       INTEGER   NOT NULL REFERENCES parents(id) ON DELETE CASCADE,
    acknowledged_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_report_acknowledgements UNIQUE (report_id, revision_no, parent_id)
);
CREATE INDEX idx_report_acknowledgements_report ON report_acknowledgements(report_id);
CREATE INDEX idx_report_acknowledgements_parent ON report_acknowledgements(parent_id);
