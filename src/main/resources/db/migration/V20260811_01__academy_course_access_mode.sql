-- =============================================================================
-- Academy — siết vai trò trên từng khoá học
-- Target DB: PostgreSQL
--
-- VẤN ĐỀ: `audience_roles` từ đầu chỉ dùng để LỌC HIỂN THỊ (xem comment ở
-- V20260806_01). Rào duy nhất tồn tại là chặn phụ huynh khỏi khoá nội bộ. Hệ quả:
-- lễ tân gõ thẳng URL khoá nghiệp vụ của sale vẫn đọc đủ nội dung, tích đủ tiến
-- độ và ĐƯỢC CẤP CHỨNG CHỈ của vai trò mình không làm. Chứng chỉ vì thế không
-- chứng minh được điều gì.
--
-- WHY thêm cột thay vì biến `audience_roles` thành phân quyền luôn?
--   Dữ liệu hiện có đã khai `audience_roles` theo nghĩa "viết cho ai". Đổi nghĩa
--   im lặng sẽ khiến mọi khoá đang khai vai trò biến mất khỏi tầm với của người
--   ngoài danh sách ngay lúc deploy. Cột riêng + DEFAULT 'OPEN' giữ nguyên hành
--   vi cho toàn bộ khoá cũ; người biên soạn bật ROLE_LOCKED trên đúng khoá cần.
--
-- WHY KHÔNG dùng CHECK constraint? Theo đúng quy ước đã chọn ở V20260806_01:
--   ddl-auto=update không tự sửa CHECK cũ, mỗi lần thêm giá trị enum lại phải
--   nhớ viết migration DROP/ADD. Ràng buộc tập giá trị đặt ở tầng Java enum
--   (AcademyAccessMode, @Enumerated(STRING)).
-- =============================================================================

ALTER TABLE academy_courses
    ADD COLUMN IF NOT EXISTS access_mode VARCHAR(20) NOT NULL DEFAULT 'OPEN';

COMMENT ON COLUMN academy_courses.access_mode IS
    'OPEN = ai cũng học được, audience_roles chỉ là gợi ý hiển thị. '
    'ROLE_LOCKED = chỉ người học có vai trò nằm trong audience_roles mới đọc/học/nhận chứng chỉ.';

-- Bẫy dữ liệu: khoá ROLE_LOCKED mà audience_roles rỗng thì không ai học được.
-- Không đặt CHECK (lý do ở trên) — service chặn ở đường ghi. Câu này để soát tay
-- sau khi biên soạn:
--   SELECT id, slug FROM academy_courses
--   WHERE access_mode = 'ROLE_LOCKED' AND COALESCE(TRIM(audience_roles), '') = '';

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE academy_courses DROP COLUMN IF EXISTS access_mode;
