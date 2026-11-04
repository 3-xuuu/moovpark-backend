-- CRM Phase 5: chiến dịch v2 (nháp, hẹn giờ, thị trường, chống gửi trùng, loại người nhận mới).
-- Chỉ THÊM cột/bảng/index: app cũ vẫn đọc và ghi được schema này nếu phải rollback code.
--
-- V130 chứ không phải V128/V129: track D giữ V128,V129 và merge trước. Track 5 chạy sau với V130,V131.
-- Đánh số cao hơn V127 (cao nhất hiện có trong worktree) để Flyway chạy sau.

-- ───────────────────────── 1) Nháp và hẹn giờ của chiến dịch ─────────────────────────
ALTER TABLE crm_campaigns
    -- Lúc chiến dịch DRAFT sẽ được đưa vào hàng đợi. Lưu UTC để job không phụ thuộc múi giờ máy chủ.
    ADD COLUMN scheduled_at             TIMESTAMP,
    -- Nội dung chụp lúc lưu/hẹn giờ: sửa mẫu sau đó không làm đổi thư đã duyệt.
    ADD COLUMN subject_snapshot         VARCHAR(255),
    ADD COLUMN body_markdown_snapshot   TEXT,
    -- Chụp cả khung/thương hiệu, không chỉ tiêu đề + thân: preheader/hero/CTA/locale cũng không được đổi sau khi duyệt.
    ADD COLUMN layout_snapshot          VARCHAR(20),
    ADD COLUMN preheader_snapshot       VARCHAR(160),
    ADD COLUMN hero_image_url_snapshot  VARCHAR(500),
    ADD COLUMN hero_alt_snapshot        VARCHAR(200),
    ADD COLUMN cta_label_snapshot       VARCHAR(80),
    ADD COLUMN cta_url_snapshot         VARCHAR(500),
    ADD COLUMN locale_snapshot          VARCHAR(10),
    -- Bộ lọc đã lưu làm nguồn người nhận; null = dùng filters JSON như cũ.
    ADD COLUMN audience_saved_view_id   INTEGER REFERENCES crm_saved_views(id) ON DELETE SET NULL,
    -- Số người nhận người dùng đã xác nhận ở bước xem trước; lệch lúc gửi thì dừng để xem lại.
    ADD COLUMN expected_count           INTEGER,
    -- Khoá chống tạo nháp/gửi lặp do mạng hoặc bấm hai lần. Chỉ duy nhất khi có giá trị.
    ADD COLUMN client_request_id        VARCHAR(64),
    ADD COLUMN schedule_request_id      VARCHAR(64),
    -- Mỗi chiến dịch thuộc MỘT thị trường. NULL = chiến dịch cũ trước Phase 5 (không lọc thị trường).
    ADD COLUMN country                  VARCHAR(10);

-- Tạo nháp lặp với cùng client_request_id trả lại chiến dịch cũ, không tạo thêm.
CREATE UNIQUE INDEX uq_crm_campaigns_client_request_id
    ON crm_campaigns (client_request_id) WHERE client_request_id IS NOT NULL;
-- Hẹn giờ lặp với cùng schedule_request_id không đặt lịch hai lần.
CREATE UNIQUE INDEX uq_crm_campaigns_schedule_request_id
    ON crm_campaigns (schedule_request_id) WHERE schedule_request_id IS NOT NULL;
-- Job hẹn giờ chỉ quét DRAFT đã tới hạn, không quét cả bảng.
CREATE INDEX idx_crm_campaigns_due
    ON crm_campaigns (scheduled_at)
    WHERE status = 'DRAFT' AND scheduled_at IS NOT NULL;
CREATE INDEX idx_crm_campaigns_country_created
    ON crm_campaigns (country, created_at DESC);

-- ───────────────────────── 2) Loại người nhận mới ─────────────────────────
-- Giữ nguyên các mã cũ (báo cáo Q.3 đọc thẳng chuỗi này); thêm mã của Phase 5.
-- NOT VALID: không quét lại dữ liệu cũ khi migrate, nhưng mọi dòng MỚI vẫn bị kiểm.
ALTER TABLE crm_campaign_exclusions
    ADD CONSTRAINT ck_crm_campaign_exclusions_reason CHECK (reason_code IN (
        'COMPLAINED', 'UNSUBSCRIBED', 'HARD_BOUNCED',
        'CONSENT_UNDOCUMENTED', 'CONSENT_WITHDRAWN', 'NO_CONSENT',
        'OUT_OF_MARKET', 'FREQUENCY_CAP', 'MISSING_VARIABLES', 'GDPR_NO_BASIS'
    )) NOT VALID;

-- Báo cáo "vì sao khách này không nhận" lọc theo khách trong một chiến dịch.
CREATE INDEX idx_crm_campaign_exclusions_contact
    ON crm_campaign_exclusions (contact_id, campaign_id);

-- ───────────────────────── 3) Trần tần suất 1 khách/7 ngày ─────────────────────────
-- Tìm khách vừa nhận thư chiến dịch trong 7 ngày. Đếm thư đã gửi (sent_at) và thư đang xếp hàng (QUEUED)
-- để hai chiến dịch liền nhau không cùng gửi cho một khách.
CREATE INDEX idx_crm_messages_campaign_sent
    ON crm_messages (contact_id, sent_at)
    WHERE campaign_id IS NOT NULL AND sent_at IS NOT NULL;
CREATE INDEX idx_crm_messages_campaign_queued
    ON crm_messages (contact_id, created_at)
    WHERE campaign_id IS NOT NULL AND status = 'QUEUED';

COMMENT ON COLUMN crm_campaigns.scheduled_at IS 'Giờ UTC sẽ xếp hàng; status vẫn DRAFT tới lúc job chạy';
COMMENT ON COLUMN crm_campaigns.country IS 'Thị trường của chiến dịch (ISO-2); NULL với chiến dịch tạo trước Phase 5';
COMMENT ON COLUMN crm_campaigns.expected_count IS 'Người nhận người dùng đã xác nhận; lệch lúc gửi thì dừng';
