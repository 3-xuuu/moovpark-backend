-- Phase Z: Zalo OA vào Hộp thư. Chỉ thêm cột/bảng mới và nới CHECK để rollback an toàn.
-- Số V104_16 là tạm: kiểm flyway_schema_history trên prod trước khi merge.

-- Id người dùng Zalo (theo OA) để ghép tin đến về đúng khách. Duy nhất: một người Zalo là một khách.
ALTER TABLE crm_contacts ADD COLUMN zalo_user_id VARCHAR(40);
CREATE UNIQUE INDEX uq_crm_contacts_zalo_user ON crm_contacts (zalo_user_id) WHERE zalo_user_id IS NOT NULL;

-- Kênh thư: thêm ZALO (V104_15 mới chỉ cho EMAIL).
ALTER TABLE crm_messages DROP CONSTRAINT ck_crm_messages_channel;
ALTER TABLE crm_messages ADD CONSTRAINT ck_crm_messages_channel CHECK (channel IN ('EMAIL', 'ZALO'));
-- Tìm tin Zalo đến gần nhất của một khách (cửa sổ 48 giờ trả lời).
CREATE INDEX idx_crm_messages_zalo_in ON crm_messages (contact_id, created_at DESC) WHERE channel = 'ZALO' AND direction = 'IN';

-- Token của OA: đúng MỘT dòng (id = 1). Cột token được mã hoá ở tầng ứng dụng (EncryptedStringConverter); refresh token của
-- Zalo xoay vòng (mỗi lần làm mới sinh token mới, token cũ mất hiệu lực) nên phải lưu bản mới ngay trong cùng transaction.
CREATE TABLE crm_zalo_tokens (
    id                 SMALLINT PRIMARY KEY CHECK (id = 1),
    access_token       TEXT        NOT NULL,
    refresh_token      TEXT        NOT NULL,
    access_expires_at  TIMESTAMP   NOT NULL,
    refresh_expires_at TIMESTAMP,
    updated_at         TIMESTAMP   NOT NULL DEFAULT now(),
    updated_by         INTEGER     REFERENCES users(id)
);
