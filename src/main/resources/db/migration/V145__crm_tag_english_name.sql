-- Đổi tag hệ thống "chua-dong-y-ban-tin" thành tên tiếng Anh "no-newsletter-consent" (06/11): nhân viên nước ngoài cũng
-- dùng CRM nên tag hiển thị phải đọc được. Chỉ đổi tên; ý nghĩa (khách chưa đồng ý/đã rút đồng ý nhận bản tin) giữ nguyên.
-- Khách đã có sẵn tag mới (không nên xảy ra) thì chỉ xoá tag cũ để khỏi vướng khoá chính (contact_id, tag).
DELETE FROM crm_contact_tags old
WHERE old.tag = 'chua-dong-y-ban-tin'
  AND EXISTS (SELECT 1 FROM crm_contact_tags n WHERE n.contact_id = old.contact_id AND n.tag = 'no-newsletter-consent');

UPDATE crm_contact_tags SET tag = 'no-newsletter-consent' WHERE tag = 'chua-dong-y-ban-tin';

-- Bộ lọc đã lưu có thể nhắc tag cũ; bản chụp bộ lọc của chiến dịch đã gửi giữ nguyên làm lịch sử.
UPDATE crm_saved_views SET filters = REPLACE(filters, 'chua-dong-y-ban-tin', 'no-newsletter-consent')
WHERE filters LIKE '%chua-dong-y-ban-tin%';
