-- V74 — Chiến dịch mời quay lại cho cựu học viên (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6).
--
-- Chỉ gửi cho phụ huynh ĐÃ ĐỒNG Ý nhận tin ưu đãi: đồng ý do chính phụ huynh bật trên app (hoặc tick lúc đăng ký lớp), hoặc nhân
-- viên ghi nhận khi phụ huynh đồng ý trực tiếp; mặc định là CHƯA đồng ý. Mỗi chiến dịch chụp lại điều kiện chọn người nhận và nội
-- dung theo ngôn ngữ; mỗi phụ huynh nhận tối đa một tin mỗi chiến dịch và không quá một chiến dịch trong 30 ngày.
ALTER TABLE parents
    ADD COLUMN marketing_consent        BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN marketing_consent_at     TIMESTAMP,
    ADD COLUMN marketing_consent_source VARCHAR(16);
ALTER TABLE parents ADD CONSTRAINT ck_parents_marketing_consent_source
    CHECK (marketing_consent_source IS NULL OR marketing_consent_source IN ('APP', 'STAFF'));

-- status: DRAFT (chưa gửi, sửa được) | SENT (đã gửi, bất biến).
-- audience: {"endedFromMonthsAgo": n, "endedToMonthsAgo": n, "courseId": n | null}
-- messages: {"vi": {"title": "...", "body": "..."}, "en": {...}} — gửi theo ngôn ngữ của trung tâm, rơi về "en" rồi bản đầu tiên.
CREATE TABLE winback_campaigns (
    id                 SERIAL PRIMARY KEY,
    root_tenant_id     INTEGER      NOT NULL REFERENCES partners(id),
    name               VARCHAR(200) NOT NULL,
    status             VARCHAR(8)   NOT NULL DEFAULT 'DRAFT',
    audience           JSONB        NOT NULL,
    messages           JSONB        NOT NULL,
    recipient_count    INTEGER      NOT NULL DEFAULT 0,
    created_by_user_id INTEGER,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at            TIMESTAMP,
    sent_by_user_id    INTEGER,
    CONSTRAINT ck_winback_campaigns_status CHECK (status IN ('DRAFT', 'SENT'))
);
CREATE INDEX idx_winback_campaigns_root ON winback_campaigns(root_tenant_id, created_at);

-- Một dòng mỗi phụ huynh nhận tin. returned_*: học viên của phụ huynh vào lớp lại (đơn được xác nhận) sau khi nhận tin.
CREATE TABLE winback_recipients (
    id                       SERIAL PRIMARY KEY,
    campaign_id              INTEGER   NOT NULL REFERENCES winback_campaigns(id) ON DELETE CASCADE,
    parent_id                INTEGER   NOT NULL REFERENCES parents(id) ON DELETE CASCADE,
    student_id               INTEGER   NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    sent_at                  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    returned_at              TIMESTAMP,
    returned_registration_id INTEGER   REFERENCES registration_requests(id) ON DELETE SET NULL,
    CONSTRAINT uq_winback_recipients UNIQUE (campaign_id, parent_id)
);
CREATE INDEX idx_winback_recipients_student ON winback_recipients(student_id, sent_at);
CREATE INDEX idx_winback_recipients_parent ON winback_recipients(parent_id, sent_at);
