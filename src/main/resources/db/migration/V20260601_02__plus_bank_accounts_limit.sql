-- ============================================================================
-- V20260601_02: Chinh limit tai khoan ngan hang cua goi PROFESSIONAL_PLUS = 3.
--
-- WHY can migration rieng (khong sua V20260530_01)?
--   Seed goc dung guard NOT EXISTS → chi chay tren fresh DB. DB da seed (Plus
--   bank = -1/unlimited) se KHONG nhan thay doi neu chi sua file cu. Hon nua sua
--   migration da apply pha Flyway checksum. → UPDATE qua migration moi, idempotent.
--
-- BOI CANH (user chot 2026-06-01): Plus van full ∞ cac quota khac, RIENG tai khoan
--   ngan hang gioi han 3 (Pro = 1). Cac cot khac giu nguyen.
-- ============================================================================

UPDATE plan_limits pl
SET max_bank_accounts = 3,
    updated_at        = NOW()
FROM subscription_plans sp
WHERE pl.plan_id = sp.id
  AND sp.code = 'PROFESSIONAL_PLUS'
  AND pl.max_bank_accounts IS DISTINCT FROM 3;
