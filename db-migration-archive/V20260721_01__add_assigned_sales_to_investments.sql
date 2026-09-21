-- Chuẩn bị cho vai trò SYSTEM_SALES sau này (chưa tạo role đợt này).
-- PortalRecipientResolver ưu tiên gửi mail cho sales phụ trách nếu có, không thì
-- fallback property/SYSTEM_ADMIN. Cột nullable, ADD COLUMN thuần — an toàn trên
-- dữ liệu sản xuất đang chạy.
ALTER TABLE investments
  ADD COLUMN assigned_sales_id BIGINT;
