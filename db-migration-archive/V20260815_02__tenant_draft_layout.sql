-- ============================================================================
-- V20260815_02: Draft columns cho tenant_settings — sua landing page KHONG
--   dung thang len trang that (B1, xem TENANT_TEMPLATE_BUILDER_PLAN.md).
--
-- WHY 3 cot rieng thay vi 1 cot JSON gop?
--   layout_config_draft mirror layout_config (list), landing_copy_draft mirror
--   landing_copy (map) — giu CUNG kieu du lieu voi cot live tuong ung de code
--   doc/ghi khong phai serialize/deserialize khac nhau giua live va draft.
--
-- WHY draft_updated_at rieng (khong dung updated_at co san cua BaseEntity)?
--   updated_at cua entity phan anh lan sua GAN NHAT bat ke live hay draft — khong
--   du de UI hien "ban co thay doi CHUA XUAT BAN tu luc nao". Publish/discard se
--   null draft_updated_at → NULL = khong co draft dang cho.
--
-- WHY nullable, khong backfill?
--   NULL o ca 3 cot = tenant chua tung dung draft → editor autosave lan dau moi
--   tao. Khong anh huong tenant hien tai (dang sua thang len live, hanh vi cu
--   VAN CHAY cho toi khi FE chuyen sang goi saveDraft/publishDraft).
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS layout_config_draft TEXT,
    ADD COLUMN IF NOT EXISTS landing_copy_draft  TEXT,
    ADD COLUMN IF NOT EXISTS draft_updated_at     TIMESTAMP;
