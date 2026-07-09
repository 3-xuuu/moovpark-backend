-- Kịch bản trả lời (school-web Phase 6b). Đoạn văn soạn sẵn mà SALES / lễ tân chèn
-- vào chat hoặc vào ghi chú tư vấn.
--
-- WHY: mỗi nhân viên mới lại tự nghĩ lại cách trả lời "học phí bao nhiêu". Câu trả
-- lời khác nhau giữa các người, và câu hay nhất chết theo người nghỉ việc.
--
-- Sở hữu bởi NODE (root hoặc chi nhánh), giống `leads`: root thấy cả cây nhờ query
-- OR-children, chi nhánh chỉ thấy của mình. Không có cột branch_id thứ hai.
--
-- PostgreSQL.

CREATE TABLE IF NOT EXISTS message_templates (
    id          SERIAL PRIMARY KEY,
    partner_id  INTEGER      NOT NULL,
    -- Nhóm để lọc nhanh trong danh sách dài: học phí / lịch học / học thử / khác.
    category    VARCHAR(50),
    title       VARCHAR(200) NOT NULL,
    body        TEXT         NOT NULL,
    -- Thứ tự hiển thị do chủ trường quyết. Nhỏ hơn = lên trước.
    sort_order  INTEGER      NOT NULL DEFAULT 0,
    -- Tắt tạm mà không mất nội dung (bảng giá cũ, chương trình hết hạn).
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    -- Đếm số lần chèn. Nguồn duy nhất trả lời "kịch bản nào thật sự được dùng".
    usage_count INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_message_template_partner
    ON message_templates (partner_id, sort_order);
