-- ============================================================================
-- V20260611_04: Snapshot promo code da ap vao invoice_subscriptions.
-- Target DB: PostgreSQL
--
-- WHY snapshot vao invoice (giong unit_price_*/discount_percent da co)?
--  - Hoa don phai immutable: amount thuc thu = total goc - promo_discount_amount.
--    Luu lai ma + so tien giam de audit / hien hoa don / doi soat gateway.
--  - promo_code_id la "log redemption" gon nhe: dem luot ma da dung = COUNT
--    invoice PAID co promo_code_id nay (khong can bang redemptions rieng).
-- ============================================================================

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS promo_code_id          BIGINT       NULL,
    ADD COLUMN IF NOT EXISTS promo_code             VARCHAR(40)  NULL,
    ADD COLUMN IF NOT EXISTS promo_discount_amount  BIGINT       NULL;

-- Truy van doi soat luot dung 1 ma.
CREATE INDEX IF NOT EXISTS ix_invoice_sub_promo_code_id
    ON invoice_subscriptions(promo_code_id);
