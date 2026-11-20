-- Nâng Talent Lite lên MoovOS giữ nguyên dữ liệu (docs/TALENT_PLAN.md Phase 1): partner giữ NGUYÊN id, nên tin tuyển,
-- hồ sơ ứng tuyển và ví Credits không phải di chuyển; chỉ đổi tenant_kind sang MOOVOS và gắn chủ sở hữu (users).
ALTER TABLE partners
    -- Lúc nâng cấp. Khác null = tổ chức này từng là Lite: vẫn đăng nhập được /employer (talent_employer_members còn).
    ADD COLUMN talent_upgraded_at TIMESTAMP,
    -- true = vẫn áp luật Talent của Lite (3 tin miễn phí, duyệt, Credits) cho tới khi có add-on TALENT_NETWORK, để gói
    -- Trial / gói giữa (không kèm add-on) không làm mất tin đang chạy. Có add-on thì luật MoovOS tự thay thế.
    ADD COLUMN talent_lite_rules BOOLEAN NOT NULL DEFAULT FALSE;

-- Chặn lách hạn mức miễn phí: tổ chức đã nâng cấp vẫn giữ MST / SĐT, không đăng ký Lite mới bằng cùng MST / SĐT.
DROP INDEX ux_partners_lite_tax_code;
DROP INDEX ux_partners_lite_phone_hash;
CREATE UNIQUE INDEX ux_partners_lite_tax_code ON partners (tax_code)
    WHERE (tenant_kind = 'TALENT_LITE' OR talent_upgraded_at IS NOT NULL) AND tax_code IS NOT NULL;
CREATE UNIQUE INDEX ux_partners_lite_phone_hash ON partners (lite_phone_hash)
    WHERE (tenant_kind = 'TALENT_LITE' OR talent_upgraded_at IS NOT NULL) AND lite_phone_hash IS NOT NULL;
