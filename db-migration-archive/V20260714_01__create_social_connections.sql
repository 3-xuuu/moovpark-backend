-- Kết nối trang mạng xã hội (Facebook Page / Instagram business) của từng trung tâm.
--
-- WHY bảng riêng, không nhét cột vào partners:
--   Một complex có thể có nhiều Page (mỗi chi nhánh một fanpage), và mỗi kết nối
--   mang một Page Access Token riêng + trạng thái subscribe riêng. Quan hệ 1-nhiều
--   nên tách bảng. partner_id trỏ tới node SỞ HỮU lead (root hoặc chi nhánh).
--
-- Định tuyến webhook: Meta bắn event kèm entry[].id = page_id. page_id là khoá tra
--   ngược ra trung tâm nào, nên phải UNIQUE toàn hệ thống — một Page chỉ gắn được vào
--   đúng một trung tâm.
CREATE TABLE social_connections (
    id                 SERIAL PRIMARY KEY,
    partner_id         INTEGER      NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    provider           VARCHAR(20)  NOT NULL,               -- FACEBOOK | INSTAGRAM
    page_id            VARCHAR(64)  NOT NULL UNIQUE,         -- FB Page id (khoá định tuyến webhook)
    page_name          VARCHAR(255),
    ig_account_id      VARCHAR(64),                          -- IG business account gắn với Page (nếu có)
    -- Page Access Token dài hạn, MÃ HOÁ at rest (AES-GCM). Không bao giờ trả ra FE.
    page_access_token  TEXT         NOT NULL,
    token_expiry       TIMESTAMP,                            -- null = long-lived không hết hạn cứng
    subscribed_fields  VARCHAR(255),                         -- danh sách field đã subscribe, phân tách dấu phẩy
    status             VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE', -- ACTIVE | ERROR | REVOKED
    last_error         VARCHAR(500),
    created_at         TIMESTAMP,
    updated_at         TIMESTAMP
);

CREATE INDEX idx_social_connections_partner ON social_connections(partner_id);
