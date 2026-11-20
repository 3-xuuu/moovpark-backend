-- Talent Lite (docs/TALENT_PLAN.md Phase 1a): tổ chức KHÔNG dùng MoovOS tự đăng ký trên talent.moovpark.com.
-- Mỗi tổ chức Lite là một dòng partners với tenant_kind = 'TALENT_LITE' (không tạo bảng "employer" song song),
-- nhờ vậy job_posts.partner_id, kanban, matching dùng lại nguyên vẹn. Mọi partner cũ là MOOVOS.

ALTER TABLE partners
    ADD COLUMN tenant_kind VARCHAR(20) NOT NULL DEFAULT 'MOOVOS',
    ADD COLUMN org_type    VARCHAR(20),
    ADD COLUMN tax_code    VARCHAR(20),
    ADD COLUMN verified_at TIMESTAMP,
    -- HMAC(SĐT chuẩn hoá) — cột phone mã hoá IV ngẫu nhiên nên không so trùng trực tiếp được. Chỉ điền cho Lite
    -- để chặn một tổ chức mở nhiều tài khoản lấy thêm hạn mức tin miễn phí.
    ADD COLUMN lite_phone_hash VARCHAR(64);

ALTER TABLE partners
    ADD CONSTRAINT partners_tenant_kind_check CHECK (tenant_kind IN ('MOOVOS', 'TALENT_LITE')),
    ADD CONSTRAINT partners_org_type_check
        CHECK (org_type IS NULL OR org_type IN ('CENTER', 'SCHOOL', 'TRAINING_SYSTEM', 'TUTOR_CENTER'));

CREATE INDEX ix_partners_tenant_kind ON partners (tenant_kind) WHERE tenant_kind <> 'MOOVOS';
-- Một MST / một SĐT chỉ mở được một tài khoản Lite (một hạn mức miễn phí cho mỗi tổ chức thật).
CREATE UNIQUE INDEX ux_partners_lite_tax_code ON partners (tax_code)
    WHERE tenant_kind = 'TALENT_LITE' AND tax_code IS NOT NULL;
CREATE UNIQUE INDEX ux_partners_lite_phone_hash ON partners (lite_phone_hash)
    WHERE tenant_kind = 'TALENT_LITE' AND lite_phone_hash IS NOT NULL;

-- Danh tính đăng nhập Lite: email (OTP) -> partner. Tạm thời mỗi tổ chức một thành viên.
CREATE TABLE talent_employer_members (
    id          SERIAL PRIMARY KEY,
    partner_id  INTEGER NOT NULL REFERENCES partners (id),
    email       TEXT NOT NULL,
    email_hash  VARCHAR(64) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP
);
CREATE UNIQUE INDEX ux_talent_employer_members_email_hash ON talent_employer_members (email_hash);
CREATE INDEX ix_talent_employer_members_partner ON talent_employer_members (partner_id);
