-- Tenant tu chon ngon ngu duoc dich + ban dich phai duyet moi hien thi.
-- Xem docs/TRANSLATION_OPT_IN_PLAN.md.
--
-- WHY 3 cot nay:
--   1. partners.translation_langs      -> danh sach ngon ngu Azure duoc phep dich sang,
--                                         quyet dinh boi tenant thay vi hang so toan cuc.
--   2. partners.require_translation_approval -> cong duyet BAT/TAT theo tung tenant. Mac
--                                         dinh FALSE = giu nguyen hanh vi hien tai cho moi
--                                         tenant dang chay (khong hoi quy).
--   3. translation_reviews.draft_i18n  -> ban dich may cho duyet. Chi khi duyet moi copy
--                                         sang cot *_i18n cua entity (= ban DANG hien thi).

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS translation_langs TEXT;

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS require_translation_approval BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE translation_reviews
    ADD COLUMN IF NOT EXISTS draft_i18n TEXT;

COMMENT ON COLUMN partners.translation_langs IS
    'JSON array ngon ngu duoc dich sang cho tenant nay, vd ["en","vi"]. NULL = thua ke contentTranslationLangs toan cuc.';
COMMENT ON COLUMN partners.require_translation_approval IS
    'TRUE = ban dich may nam o translation_reviews.draft_i18n, chi hien thi sau khi duyet.';
COMMENT ON COLUMN translation_reviews.draft_i18n IS
    'JSON map lang->text ban dich may dang cho duyet. NULL khi khong co gi cho duyet.';

-- Backfill tenant DANG CHAY = dung 6 ngon ngu hien hanh (contentTranslationLangs luc nay).
--
-- WHY backfill tuong minh thay vi de NULL?
--   NULL nghia la "thua ke danh sach toan cuc". Neu sau nay them fr/es vao
--   contentTranslationLangs thi MOI tenant cu se bi keo theo chi phi Azure ma khong ai bam
--   nut — dung dieu ta muon tranh. Ghi ro rang gia tri hien tai de viec mo ngon ngu moi
--   luon la hanh dong co y cua tung tenant.
--
-- Chi ghi cho partner ROOT (parent_id IS NULL): zone/branch dung theo cay cha.
UPDATE partners
SET translation_langs = '["en","vi","zh","th","id","ms"]'
WHERE parent_id IS NULL
  AND translation_langs IS NULL;
