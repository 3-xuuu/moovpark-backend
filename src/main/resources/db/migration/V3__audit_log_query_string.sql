-- V3 — P1-10 (docs/security/ROLE-AUDIT.md), docs/security/ROLE-FIX-LOG.md.
--
-- Thêm cột query_string vào audit_logs. AuditLogFilter giờ ghi cả GET (trước chỉ
-- ghi POST/PUT/PATCH/DELETE), nhưng path một mình không đủ để điều tra rò rỉ qua
-- tham số truy vấn — 4/4 lỗ hổng rò chéo tenant ở ROLE-AUDIT-VERIFY.md đều thuộc
-- dạng "GET .../certificates?partnerId=B", tham số nằm ở query string chứ không
-- ở path. Nullable vì mọi dòng ghi trước đợt này không có giá trị này.
--
-- varchar(2000) — rộng hơn path (500) vì query string có thể dài hơn nhiều khi
-- gộp nhiều filter cùng lúc; request vượt ngưỡng này rơi vào catch sẵn có trong
-- AuditLogService.record (không làm vỡ request thật, chỉ log WARN và mất dòng đó
-- — cùng cách xử lý đã áp dụng cho path từ trước).

ALTER TABLE audit_logs ADD COLUMN query_string VARCHAR(2000);

COMMENT ON COLUMN audit_logs.query_string IS 'Query string tho cua request (vd "partnerId=5&status=ACTIVE") -- null cho request khong co query string hoac ghi tu truoc dot P1-10.';
