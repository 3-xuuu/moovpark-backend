-- Franchise Guide: file tài liệu (PDF) cho khách tải sau khi điền form đăng ký.
-- URL chỉ trả về ở response POST lead (gate), không lộ trong getPublicPage.
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS guide_file_url VARCHAR(500);
