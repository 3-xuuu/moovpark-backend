-- Gộp phễu "consultations" (form tư vấn trên trang public) vào "leads".
--
-- WHY: hai bảng đang mô tả CÙNG một thứ — phụ huynh tiềm năng gửi form từ trang
-- tenant. `consultations` chỉ có status 4 trạng thái và không gán được SALES,
-- không ghi nhật ký chăm sóc, không vào KPI. `leads` có đủ. Giữ cả hai nghĩa là
-- lễ tân xử một bảng còn SALES chăm bảng kia, không ai thấy nhau.
--
-- Hai cột dưới là thứ duy nhất `consultations` có mà `leads` chưa có.
-- PostgreSQL.

-- Phụ huynh quan tâm cái gì (khoá học / trại hè / tham quan). Chuỗi tự do vì
-- form public để người dùng gõ, không phải chọn từ danh mục.
ALTER TABLE leads ADD COLUMN IF NOT EXISTS interests VARCHAR(255);

-- Ngày phụ huynh muốn ghé thăm. VARCHAR chứ không phải DATE: form public nhận
-- cả "cuối tuần này" lẫn "2026-08-01" tuỳ template, và một ngày không parse được
-- vẫn đáng giữ hơn là ném 400 vào mặt khách.
ALTER TABLE leads ADD COLUMN IF NOT EXISTS preferred_visit_date VARCHAR(50);

-- KHÔNG drop bảng `consultations` ở đây. Migration này chạy trên DB production
-- khi CI deploy; DROP TABLE là thao tác không hoàn tác được. Code Java đọc/ghi
-- bảng đã bị gỡ trong cùng commit, nên bảng nằm lại là rác vô hại. Kiểm
-- `SELECT count(*) FROM consultations` trên prod rồi drop tay khi chắc chắn.
