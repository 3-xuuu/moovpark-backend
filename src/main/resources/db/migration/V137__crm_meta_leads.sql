-- V137 — Lead Ads của page Moov đổ vào CRM (Phase E1).
--
-- Nguồn META_LEAD tách khỏi INBOUND/WEB_CONTACT: lead do khách điền form quảng cáo, không phải thư tự viết tới,
-- và cần lọc/đối chiếu riêng với chiến dịch Meta.
--
-- email_kind: META_LEAD có thể không kèm email. Ta vẫn phải tạo khách (SĐT là kênh liên hệ chính) nên địa chỉ
-- meta-<leadgen_id>@meta.invalid là địa chỉ GIẢ, không được gửi thư. Cột này nói rõ địa chỉ thật hay giả để mọi
-- luồng gửi/chiến dịch về sau loại trừ mà không phải đoán theo domain.
--
-- Additive: app cũ đọc bảng vẫn chạy; chỉ app cũ gặp dòng source META_LEAD sẽ lỗi enum, nên rollback phải chuẩn hoá
-- source trước (xem cuối file).
ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
    CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND', 'META_LEAD'));

ALTER TABLE crm_contacts ADD COLUMN email_kind VARCHAR(20) NOT NULL DEFAULT 'REAL';
ALTER TABLE crm_contacts ADD CONSTRAINT ck_crm_contacts_email_kind
    CHECK (email_kind IN ('REAL', 'PLACEHOLDER'));

-- Nội dung form (form_id/campaign/ad_id/câu hỏi tuỳ biến) không phải PII bắt buộc nhưng sale cần thấy khi mở khách.
-- Cột riêng thay vì nhét vào consent_note: consent_note là căn cứ pháp lý, không được trộn nội dung quảng cáo.
ALTER TABLE crm_contacts ADD COLUMN source_note TEXT;

-- Lọc lead Meta theo thời gian và trạng thái email giả. idx_crm_contacts_source_updated đã có từ V104_8 nhưng không
-- mang email_kind; index hẹp này phục vụ báo cáo "lead Meta 24h" và rà địa chỉ giả trước khi bật chiến dịch.
CREATE INDEX IF NOT EXISTS idx_crm_contacts_source_email_kind ON crm_contacts (source, email_kind);

-- Đếm lead Meta trong 24h và tìm lần nhận gần nhất cho màn trạng thái admin.
CREATE INDEX IF NOT EXISTS idx_crm_events_type_occurred ON crm_events (type, occurred_at DESC);

-- Rollback (chạy TAY trước khi hạ code):
--   UPDATE crm_contacts SET source = 'MANUAL' WHERE source = 'META_LEAD';
--   DROP INDEX IF EXISTS idx_crm_events_type_occurred;
--   DROP INDEX IF EXISTS idx_crm_contacts_source_email_kind;
--   ALTER TABLE crm_contacts DROP COLUMN IF EXISTS source_note;
--   ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS ck_crm_contacts_email_kind;
--   ALTER TABLE crm_contacts DROP COLUMN IF EXISTS email_kind;
--   ALTER TABLE crm_contacts DROP CONSTRAINT IF EXISTS crm_contacts_source_check;
--   ALTER TABLE crm_contacts ADD CONSTRAINT crm_contacts_source_check
--       CHECK (source IN ('PARTNER', 'EMPLOYER_INQUIRY', 'WEB_CONTACT', 'IMPORT', 'MANUAL', 'INBOUND'));
