-- Xoá bảng `consultations`. Đã gộp vào `leads` ở V20260710_02, và toàn bộ code Java
-- đọc/ghi bảng (entity, repo, service, controller, DTO) đã bị gỡ trong cùng đợt.
--
-- KHÔNG backfill: bảng chỉ chứa dữ liệu test do dev tự tạo, xác nhận 2026-07-10.
-- Nếu về sau cần lịch sử form tư vấn, nguồn là `leads` với source IN ('WEB_FORM',
-- 'FANPAGE', 'ZALO').
--
-- PostgreSQL.

DROP TABLE IF EXISTS consultations;
