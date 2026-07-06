-- Franchise page: thêm 2 section động (mirror thelittlegymfranchise.com):
--   steps        = timeline các bước tham gia [{id,value,title,description}]
--   testimonials = cảm nhận chủ NQ [{id,value=tên,label=vai trò,description=quote}]
-- i18n dùng chung cột sections_i18n (composite key <itemId>.<field>) đã có sẵn.
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS steps TEXT;
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS testimonials TEXT;
