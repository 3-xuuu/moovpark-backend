-- =============================================================================
-- Payroll — mở bảng lương cho GIÁO VIÊN bên cạnh NHÂN SỰ
--
-- VẤN ĐỀ: payroll P1 (V20260811_03) neo toàn bộ vào `staffs`. Nhưng giáo viên
-- KHÔNG phải Staff — `teachers` là bảng riêng, cây tenant riêng
-- (teachers.root_tenant_id vs staffs.partner_id), quota riêng (max_teachers vs
-- max_staff), và không chỗ nào tạo Staff row cho giáo viên. Hệ quả: GV đăng
-- nhập app gọi /payslip/me ăn 403, không có đường nào nhận phiếu lương.
--
-- CÁCH LÀM: thêm `subject_type` phân biệt chủ thể nhận lương, giữ nguyên cột
-- `staff_id` làm khoá tới chủ thể đó.
--
-- WHY KHÔNG thêm cột teacher_id riêng (staff_id NULL / teacher_id NULL)?
--   Mọi truy vấn lương sẽ phải COALESCE 2 cột và mọi UNIQUE index phải viết 2
--   lần cho 2 nhánh NULL — chỗ dễ sót nhất chính là các index chống double-pay
--   ở dưới. Một cột phân loại + một cột id là hình dạng mà index diễn đạt được
--   trực tiếp.
--
-- WHY KHÔNG tạo Staff row cho mỗi giáo viên để tái dụng nguyên si?
--   Nhân đôi danh tính: GV sẽ đếm vào cả max_teachers lẫn max_staff, và mọi màn
--   quản lý nhân sự sẽ hiện thêm vài chục dòng ma. Sai ở tầng dữ liệu gốc.
--
-- WHY DEFAULT 'STAFF' + NOT NULL: mọi dòng đang có trong DB đều là nhân sự, nên
--   backfill là hằng số — không cần UPDATE, không có cửa sổ dữ liệu nửa vời.
--
-- WHY không CHECK constraint cho subject_type: theo quy ước từ V20260806_01 —
--   ddl-auto=update không tự sửa CHECK cũ. Tập giá trị ràng ở Java enum
--   (PayrollSubjectType, @Enumerated(STRING)).
-- =============================================================================

ALTER TABLE staff_compensations
    ADD COLUMN IF NOT EXISTS subject_type VARCHAR(10) NOT NULL DEFAULT 'STAFF';

ALTER TABLE payroll_items
    ADD COLUMN IF NOT EXISTS subject_type VARCHAR(10) NOT NULL DEFAULT 'STAFF';

-- ---------------------------------------------------------------------------
-- Index phải mang theo subject_type — nếu không, staff #5 và teacher #5 va nhau
--
-- ĐÂY LÀ PHẦN QUAN TRỌNG NHẤT CỦA MIGRATION NÀY. Hai unique index dưới là thứ
-- duy nhất chặn trả lương hai lần. Giữ nguyên chúng ở dạng cũ (chỉ staff_id)
-- đồng nghĩa: giáo viên có id trùng với một nhân sự sẽ KHÔNG sinh được dòng
-- BASE của mình (index báo trùng) → im lặng mất lương, không có lỗi nào nổi lên.
-- ---------------------------------------------------------------------------

-- Mỗi chủ thể chỉ có MỘT hợp đồng đang mở.
DROP INDEX IF EXISTS ux_staff_comp_open;
CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_comp_open
    ON staff_compensations (subject_type, staff_id)
    WHERE effective_to IS NULL;

-- Mỗi chủ thể chỉ có MỘT dòng lương cứng trong một kỳ.
DROP INDEX IF EXISTS ux_payroll_item_base;
CREATE UNIQUE INDEX IF NOT EXISTS ux_payroll_item_base
    ON payroll_items (period_id, subject_type, staff_id)
    WHERE item_type = 'BASE';

-- Index tra cứu: dựng lại kèm subject_type để phiếu lương của một người không
-- phải quét nhầm sang dòng của người cùng id ở bảng kia.
DROP INDEX IF EXISTS ix_payroll_item_period_staff;
CREATE INDEX IF NOT EXISTS ix_payroll_item_period_staff
    ON payroll_items (period_id, subject_type, staff_id);

DROP INDEX IF EXISTS ix_payroll_item_staff;
CREATE INDEX IF NOT EXISTS ix_payroll_item_staff
    ON payroll_items (subject_type, staff_id);

DROP INDEX IF EXISTS ix_staff_comp_staff;
CREATE INDEX IF NOT EXISTS ix_staff_comp_staff
    ON staff_compensations (subject_type, staff_id, effective_from DESC);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS ux_staff_comp_open;
-- CREATE UNIQUE INDEX ux_staff_comp_open ON staff_compensations (staff_id) WHERE effective_to IS NULL;
-- DROP INDEX IF EXISTS ux_payroll_item_base;
-- CREATE UNIQUE INDEX ux_payroll_item_base ON payroll_items (period_id, staff_id) WHERE item_type = 'BASE';
-- ALTER TABLE payroll_items DROP COLUMN IF EXISTS subject_type;
-- ALTER TABLE staff_compensations DROP COLUMN IF EXISTS subject_type;
