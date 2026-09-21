-- ============================================================================
-- Seed affiliate_rules — chua co row nao tu luc tao bang (V20260728_01), nen
-- moi commission (SaaS lan Royalty) im lang khong sinh ra du referral/attribute
-- da chay dung (accrueSaas/accrueRoyalty tra ve som khi khong tim thay rule
-- ACTIVE, chi log.warn - xem AffiliateServiceImpl).
--
-- 10% cho ca 3 dong san pham, tron doi hop dong (recurring_months=NULL).
-- recurring_months chi co y nghia voi royalty (MOOVOS_FRANCHISE/MOOVPARK_LICENSING);
-- SAAS_PROFESSIONAL luon tra 1 lan nen field nay khong dung toi.
-- ============================================================================

INSERT INTO affiliate_rules (product_line, commission_percent, recurring_months, is_active, note)
VALUES
    ('SAAS_PROFESSIONAL', 10.00, NULL, true, 'Seed 2026-07-31: 10% tren hoa don Professional, tra 1 lan cho khach moi.'),
    ('MOOVOS_FRANCHISE', 10.00, NULL, true, 'Seed 2026-07-31: 10% tren phan MoovPark thu tu royalty hang thang, tron doi hop dong.'),
    ('MOOVPARK_LICENSING', 10.00, NULL, true, 'Seed 2026-07-31: 10% tren phan MoovPark thu tu royalty hang thang, tron doi hop dong.');
