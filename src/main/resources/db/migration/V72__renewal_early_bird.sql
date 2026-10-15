-- V72 — Ưu đãi đăng ký sớm cho đề nghị tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6).
--
-- Chính sách `renewal.earlyBirdPercent` + `renewal.earlyBirdDaysBeforeEnd` cho biết giảm bao nhiêu phần trăm khi phụ huynh nhận
-- đề nghị trước hạn. Phần trăm được CHỤP lên đề nghị lúc phụ huynh nhận (chính sách đổi sau không đổi ưu đãi đã hứa), rồi
-- TuitionChargeService trừ vào phiếu thu của đơn sinh từ đề nghị đó.
ALTER TABLE renewal_offers ADD COLUMN early_bird_percent INTEGER;
ALTER TABLE renewal_offers ADD CONSTRAINT ck_renewal_offers_early_bird CHECK (early_bird_percent IS NULL OR early_bird_percent BETWEEN 1 AND 100);
