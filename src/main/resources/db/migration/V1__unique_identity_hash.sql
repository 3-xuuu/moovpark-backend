-- V1 — xem docs/ROLE-FIX-LOG.md, mục "vấn đề email/username trùng" (21/09/2026).
--
-- UNIQUE(users.email) / UNIQUE(users.username) hiện có (uk6dotkott2kjsp8vw4d0m25fb7,
-- ukr43af9ap4edm43mmtq01oddj6) nằm trên cột MÃ HOÁ (AES-256-GCM, IV ngẫu nhiên mỗi lần
-- ghi) — hai lần mã hoá CÙNG một email/username ra hai ciphertext khác nhau, nên UNIQUE
-- đó không hề chặn được trùng thật (xem User.java:29, comment sẵn trong code, và
-- IdentityBlindIndex.java:29-31: "chưa đặt UNIQUE trên cột hash"). Lookup/dedupe thật đi
-- qua email_hash/username_hash (HMAC-SHA256 xác định, không đổi theo IV) — nhưng hai cột
-- đó lại chưa từng có UNIQUE. Đổi lại cho đúng: UNIQUE trên cột hash (chỗ thật sự nhận
-- diện trùng), bỏ UNIQUE vô dụng trên cột mã hoá.
--
-- Đã xác nhận trước khi viết migration này (chỉ đọc — xem docs/ROLE-FIX-LOG.md): 0 nhóm
-- trùng email_hash, 0 nhóm trùng username_hash trong 11536 user hiện có trên prod —
-- migration áp được ngay, không cần dọn dữ liệu trước. 1 dòng email_hash NULL (user
-- không có email) không vi phạm UNIQUE — Postgres coi mỗi NULL phân biệt với NULL khác.
--
-- Không dùng CONCURRENTLY: chạy trong transaction của Flyway (bảng ~11.5k dòng, tạo
-- constraint mất vài giây, chấp nhận khoá ACCESS EXCLUSIVE ngắn — đã duyệt). Nếu (bất
-- ngờ) có trùng lúc migration chạy thật, ADD CONSTRAINT UNIQUE tự thất bại rõ ràng —
-- KHÔNG tự xử lý/xoá dữ liệu.

ALTER TABLE users DROP CONSTRAINT uk6dotkott2kjsp8vw4d0m25fb7; -- UNIQUE(email) cũ, vô dụng
ALTER TABLE users DROP CONSTRAINT ukr43af9ap4edm43mmtq01oddj6; -- UNIQUE(username) cũ, vô dụng

ALTER TABLE users ADD CONSTRAINT uq_users_email_hash UNIQUE (email_hash);
ALTER TABLE users ADD CONSTRAINT uq_users_username_hash UNIQUE (username_hash);
