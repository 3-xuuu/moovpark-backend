-- CRM v2, phase 0.4: đồng ý nhận thư marketing thành một cột có kiểm soát thay cho tag "chua-dong-y-ban-tin".
-- Chỉ THÊM cột: bản app cũ vẫn chạy được trên schema này nếu phải rollback (nó tiếp tục đọc tag, và ta vẫn giữ tag
-- đồng bộ với cột này trong một bản nữa; tag sẽ được bỏ ở một migration sau).

ALTER TABLE crm_contacts
    -- NOT_GIVEN là mặc định an toàn: không có bằng chứng đồng ý thì không đưa vào chiến dịch.
    ADD COLUMN marketing_consent    VARCHAR(20) NOT NULL DEFAULT 'NOT_GIVEN'
        CHECK (marketing_consent IN ('GRANTED', 'NOT_GIVEN', 'WITHDRAWN')),
    -- Căn cứ đồng ý (nguồn, ngày, cách khách đồng ý), bắt buộc khi GRANTED. NĐ 13/2023 yêu cầu truy vết được.
    ADD COLUMN consent_basis        VARCHAR(500),
    ADD COLUMN consent_at           TIMESTAMP,
    ADD COLUMN consent_by_user_id   INTEGER REFERENCES users(id);

-- Gán trạng thái cho khách hiện có, giữ ĐÚNG hành vi hiện tại của chiến dịch (khách đủ điều kiện nhận chiến dịch trước
-- đây vẫn đủ điều kiện sau migration):
--   đã huỷ đăng ký                      -> WITHDRAWN
--   mang tag chua-dong-y-ban-tin        -> NOT_GIVEN
--   còn lại                             -> GRANTED
-- CẦN PHÁP CHẾ XÁC NHẬN: nhánh GRANTED coi "chưa bị đánh dấu là chưa đồng ý" như đã đồng ý, đúng như bản cũ đang làm.
UPDATE crm_contacts c SET
    marketing_consent = CASE
        WHEN c.unsubscribed_at IS NOT NULL THEN 'WITHDRAWN'
        WHEN EXISTS (SELECT 1 FROM crm_contact_tags t WHERE t.contact_id = c.id AND t.tag = 'chua-dong-y-ban-tin') THEN 'NOT_GIVEN'
        ELSE 'GRANTED'
    END,
    consent_at = CASE
        WHEN c.unsubscribed_at IS NOT NULL THEN c.unsubscribed_at
        WHEN EXISTS (SELECT 1 FROM crm_contact_tags t WHERE t.contact_id = c.id AND t.tag = 'chua-dong-y-ban-tin') THEN NULL
        ELSE c.created_at
    END,
    consent_basis = CASE
        WHEN c.unsubscribed_at IS NOT NULL THEN 'Khách đã huỷ đăng ký'
        WHEN EXISTS (SELECT 1 FROM crm_contact_tags t WHERE t.contact_id = c.id AND t.tag = 'chua-dong-y-ban-tin') THEN NULL
        ELSE COALESCE(NULLIF(c.consent_note, ''), 'Có sẵn trước khi theo dõi đồng ý riêng')
    END;
