-- ============================================================================
-- V20260815_05: nav_config_draft (Pha D4) — mirror layout_config_draft/
-- landing_copy_draft (V20260815_02). Editor menu header giờ đi qua CÙNG draft/
-- preview/publish flow (B1) như layout/copy — bắt buộc theo plan §D.5: header
-- là thứ hỏng dễ thấy nhất, phải xem trước qua iframe trước khi apply lên
-- trang thật.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS nav_config_draft TEXT;
