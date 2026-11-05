-- Địa chỉ trả lời "giống người thật" cho từng sales: lan.nguyen@reply.moovpark.com thay cho r+<token>@reply...
-- Alias được sinh lười (lần đầu người đó gửi thư) từ tên hiển thị, nên không cần backfill ở đây.
-- reply_copy: bản sao thư khách trả lời về hộp thư đăng nhập của sales (OFF | NOTIFY | FULL), mặc định NOTIFY.
ALTER TABLE crm_user_settings
    ADD COLUMN reply_alias VARCHAR(64),
    ADD COLUMN reply_copy  VARCHAR(10) NOT NULL DEFAULT 'NOTIFY';

ALTER TABLE crm_user_settings
    ADD CONSTRAINT chk_crm_user_settings_reply_copy CHECK (reply_copy IN ('OFF', 'NOTIFY', 'FULL'));

-- Alias là khoá tra ngược khi khách trả lời: phải duy nhất, so sánh không phân biệt hoa thường (luôn lưu chữ thường).
CREATE UNIQUE INDEX uq_crm_user_settings_reply_alias ON crm_user_settings (reply_alias) WHERE reply_alias IS NOT NULL;
