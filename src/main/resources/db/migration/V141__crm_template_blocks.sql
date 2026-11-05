-- Khung BLOCKS: thư chiến dịch dựng từ các khối kéo-thả. Khối lưu dạng JSON (TEXT: chỉ đọc/ghi nguyên khối).
ALTER TABLE crm_templates ADD COLUMN blocks TEXT;

ALTER TABLE crm_templates DROP CONSTRAINT ck_crm_templates_layout;
ALTER TABLE crm_templates ADD CONSTRAINT ck_crm_templates_layout CHECK (layout IN ('LETTER', 'NEWSLETTER', 'BLOCKS'));

-- Chiến dịch chụp khối lúc tạo/hẹn giờ như đã chụp tiêu đề, thân và khung: sửa mẫu sau đó không đổi thư đã duyệt.
ALTER TABLE crm_campaigns ADD COLUMN blocks_snapshot TEXT;
