-- Chữ ký thư kiểu Gmail cho sales (06/11): các trường có cấu trúc thay cho một ô chữ tự do.
-- Logo, tên công ty, website lấy từ brand kit nên không lưu ở đây. Cột signature cũ giữ nguyên: người chưa điền các ô
-- mới vẫn có chữ ký như trước, không mất dữ liệu.
ALTER TABLE crm_user_settings
    ADD COLUMN job_title      VARCHAR(80),
    ADD COLUMN phone          VARCHAR(30),
    ADD COLUMN zalo           VARCHAR(30),
    ADD COLUMN signature_note VARCHAR(300);
