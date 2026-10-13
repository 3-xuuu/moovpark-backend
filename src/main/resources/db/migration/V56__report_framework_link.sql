-- V56 — Nối phiếu kỳ với khung đánh giá (docs/HOC_BA_DIEN_TU_PLAN.md H2b, §4.1–4.2).
--
-- class_periods.framework_id: khung đã chốt cho lớp trong kỳ, đặt lúc kỳ sang GRADING (Q8: khung của khoá). Phiếu tạo sau đó
-- tính theo đúng phiên bản này dù khung có phiên bản mới (luật 4, 10).
-- period_reports.framework_id / framework_entries / framework_results: điểm giáo viên nhập theo mục và kết quả engine tính. Lưu
-- JSON trên dòng phiếu (và trong từng revision) thay vì bảng assessment_entries riêng: nội dung phiếu luôn được đọc và chụp
-- nguyên khối, và các truy vấn theo cột điểm của cả lớp (sổ điểm, H4) có thể thêm bảng sau mà không đổi nguồn sự thật này.
-- Phiếu cũ theo mẫu (framework_id NULL) vẫn chạy bằng report_template_id cho tới khi gỡ mẫu cũ.
ALTER TABLE class_periods
    ADD COLUMN framework_id INTEGER REFERENCES assessment_frameworks(id) ON DELETE RESTRICT;

ALTER TABLE period_reports
    ADD COLUMN framework_id      INTEGER REFERENCES assessment_frameworks(id) ON DELETE RESTRICT,
    ADD COLUMN framework_entries TEXT,
    ADD COLUMN framework_results TEXT;

CREATE INDEX idx_period_reports_framework ON period_reports(framework_id) WHERE framework_id IS NOT NULL;
