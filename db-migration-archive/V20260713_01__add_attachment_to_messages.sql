-- Chat gửi kèm ảnh / tài liệu.
--
-- Một message giờ có thể mang text VÀ/HOẶC một tệp đính kèm. Ba cột đều nullable
-- để mọi tin cũ (text thuần) không đổi ý nghĩa.
--   attachment_url  : key tương đối (local disk) hoặc URL tuyệt đối (Cloudinary),
--                     FE luôn chạy qua resolveAssetUrl. TEXT vì URL Cloudinary dài.
--   attachment_type : 'image' | 'file' — quyết định render (thumbnail vs chip tải).
--   attachment_name : tên gốc để hiển thị + đặt tên khi tải (chỉ ý nghĩa với 'file').
ALTER TABLE messages ADD COLUMN attachment_url  TEXT;
ALTER TABLE messages ADD COLUMN attachment_type VARCHAR(16);
ALTER TABLE messages ADD COLUMN attachment_name VARCHAR(255);
