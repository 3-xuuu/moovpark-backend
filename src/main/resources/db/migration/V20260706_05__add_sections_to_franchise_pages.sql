-- Franchise page sections động (mirror thelittlegymfranchise.com):
--   stats     = hàng chỉ số [{id,value,label}]
--   features  = grid why-choose [{id,icon,title,description}]
--   video_*   = khối video (url không dịch; heading/body dịch qua sections_i18n)
--   sections_i18n = i18n cache composite key <itemId>.<field> / video.heading|body
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS stats TEXT;
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS features TEXT;
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS video_url VARCHAR(500);
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS video_heading VARCHAR(255);
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS video_body TEXT;
ALTER TABLE franchise_pages ADD COLUMN IF NOT EXISTS sections_i18n TEXT;
