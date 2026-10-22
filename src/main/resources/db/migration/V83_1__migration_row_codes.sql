-- V83.1 — Migration Center Đợt 2 "dễ dùng hơn". Số 83.1 (không phải số nguyên kế tiếp) là CỐ Ý: nhánh audit/sprint1-p0 đã có V84–V91 của việc khác
-- chưa lên main. Đặt số cao hơn (vd V92) rồi để production chạy trước thì khi nhánh đó vào, V84–V91 trở thành "thấp hơn bản đã chạy" và Flyway
-- (validate-on-migrate=true) từ chối khởi động. 83.1 nằm giữa V83 và V84 nên cả hai thứ tự merge đều ổn.
--
-- Nội dung: (1) dòng kết quả mang mã + tham số thay vì một câu tiếng Anh,
--                                             (2) sửa lỗi ngay trên màn hình (migration_row_edits),
--                                             (3) tiến độ theo từng loại dữ liệu (migration_jobs.progress_json).
--
-- FE dịch theo `code` ra 8 ngôn ngữ và gom lỗi theo nguyên nhân ("37 dòng thiếu SĐT phụ huynh"). `message` giữ nguyên làm
-- bản tiếng Anh dự phòng nên các dòng đã ghi trước migration này (code NULL) vẫn hiển thị được.
ALTER TABLE migration_rows
    ADD COLUMN code        VARCHAR(40),
    ADD COLUMN params_json TEXT;

-- Gom lỗi: WHERE job_id = ? AND phase = ? AND status = 'ERROR' GROUP BY code, entity_type.
CREATE INDEX idx_migration_rows_job_phase_code ON migration_rows (job_id, phase, code);

-- Tiến độ lúc ghi theo từng loại dữ liệu: {"TEACHER": {"done": 3, "total": 3}, "STUDENT": {"done": 40, "total": 245}}.
-- progress_done / progress_total vẫn là tổng; cột này chỉ để FE hiện "Giáo viên xong · Lớp 5/8 · Học viên chưa bắt đầu".
ALTER TABLE migration_jobs ADD COLUMN progress_json TEXT;

-- Chỉnh sửa của người dùng cho một dòng nguồn (không sửa file gốc). preview/run đọc file rồi phủ các giá trị này lên theo
-- (sheet, row_no), nên "sửa tại chỗ" có hiệu lực cả lúc ghi thật mà không phải tải lại file thành một lần chuyển mới.
-- values_json: {"parent.phone": "0900000000", ...} — khoá là MigrationField.key, giá trị rỗng = xoá trường.
CREATE TABLE migration_row_edits (
    id          BIGSERIAL PRIMARY KEY,
    job_id      BIGINT       NOT NULL REFERENCES migration_jobs(id) ON DELETE CASCADE,
    sheet       VARCHAR(255) NOT NULL DEFAULT '',
    row_no      INTEGER      NOT NULL,
    values_json TEXT         NOT NULL,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_migration_row_edits UNIQUE (job_id, sheet, row_no)
);
