-- V12 — P4.10 (docs/ROLE_FUNCTION_MAP.md §11.13): lương theo đơn vị vận hành.
--
-- Luật mới: hợp đồng lương gắn với ĐƠN VỊ KÝ (staff_compensations.partner_id = root hoặc
-- chi nhánh), và đơn vị đó trả. Giáo viên dạy ở hai chi nhánh có hai hợp đồng đang mở —
-- mỗi chi nhánh trả phần buổi dạy của mình.
--
-- Trước V12, ux_staff_comp_open chỉ khoá (subject_type, staff_id): mỗi người đúng MỘT hợp
-- đồng đang mở trong cả hệ thống. Giữ nguyên thì chi nhánh thứ hai ký hợp đồng với cùng
-- giáo viên sẽ vỡ index. Thêm partner_id vào khoá: mỗi người một hợp đồng đang mở TRONG
-- MỘT đơn vị ký. Nhân viên (thuộc đúng một node) vẫn chỉ có một hợp đồng mở trong cả cây —
-- PayrollServiceImpl.setCompensation đóng hợp đồng cũ ở mọi đơn vị trước khi ký mới.
-- Chỉ nới ràng buộc, không đổi dữ liệu nào.
--
-- ux_payroll_item_base (period_id, subject_type, staff_id) giữ nguyên: kỳ lương của mỗi
-- đơn vị là một period riêng, nên một người vẫn chỉ có một dòng lương cứng trong một kỳ.

DROP INDEX IF EXISTS ux_staff_comp_open;
CREATE UNIQUE INDEX IF NOT EXISTS ux_staff_comp_open
    ON staff_compensations (subject_type, staff_id, partner_id)
    WHERE effective_to IS NULL;
