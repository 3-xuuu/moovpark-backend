-- TALENT_PLAN B7: admin được đặt phí Talent 0% (TalentFeeRateService, CHECK talent_fee_rates 0..5000) nhưng placement chụp mức
-- đó lại bị CHECK fee_rate_bps > 0, nên Hire gia sư ở trung tâm 0% lỗi 500. Placement 0% vẫn cần có: nó gán gia sư vào lớp và
-- ghi nhận gia sư do Talent mang tới; phí mỗi buổi = 0 thì job quét không ghi dòng sổ nào (TalentWalletService.chargeFee).
ALTER TABLE talent_placements DROP CONSTRAINT IF EXISTS ck_talent_placements_rate;
ALTER TABLE talent_placements ADD CONSTRAINT ck_talent_placements_rate CHECK (fee_rate_bps >= 0 AND fee_rate_bps <= 10000);
