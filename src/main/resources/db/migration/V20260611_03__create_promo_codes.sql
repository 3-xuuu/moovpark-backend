-- ============================================================================
-- V20260611_03: Promo / voucher codes cho subscription.
-- Target DB: PostgreSQL
--
-- WHY bang rieng (khong nhet vao plan_pricing)?
--  - plan_pricing.discount_percent = PROMO TOAN GOI (ai mua cung duoc giam),
--    la mot phien ban gia. Promo code la MA USER TU NHAP, co gioi han luot dung
--    / han dung / dieu kien don rieng -> vong doi va rang buoc khac han.
--  - Tach bang giu plan_pricing flat + de query active pricing nhu cu.
--
-- WHY KHONG co bang promo_redemptions rieng?
--  - Scope hien tai: KHONG gioi han so luot moi Center -> chi can dem tong luot
--    (redeemed_count) + snapshot ma vao invoice_subscriptions (lam log/audit).
--  - Khi nao can rang buoc "moi Center 1 lan" thi them bang redemptions sau.
--
-- Dual-currency (VND + SGD cents) mirror plan_pricing: KHONG convert runtime,
-- ti gia bien dong -> luu cung ca 2 cho deterministic.
-- ============================================================================

CREATE TABLE IF NOT EXISTS promo_codes (
    id                      BIGSERIAL      PRIMARY KEY,
    -- Ma user nhap. Luon luu UPPERCASE de so khop case-insensitive.
    code                    VARCHAR(40)    NOT NULL,

    -- PERCENT = giam theo %, FIXED = giam so tien co dinh (theo currency).
    discount_type           VARCHAR(16)    NOT NULL,

    -- Dung khi discount_type = PERCENT (0..100).
    percent_off             NUMERIC(5,2)   NULL,
    -- Tran giam toi da khi PERCENT (nullable = khong gioi han). Dual-currency.
    max_discount_vnd        BIGINT         NULL,
    max_discount_sgd_cents  BIGINT         NULL,

    -- Dung khi discount_type = FIXED. Dual-currency.
    amount_off_vnd          BIGINT         NULL,
    amount_off_sgd_cents    BIGINT         NULL,

    -- Dieu kien don toi thieu (nullable = khong rang buoc). Dual-currency.
    min_order_vnd           BIGINT         NULL,
    min_order_sgd_cents     BIGINT         NULL,

    -- Dieu kien ap dung. NULL = ap moi gia tri.
    --   applicable_plans   : jsonb mang code goi ['PROFESSIONAL','PROFESSIONAL_PLUS']
    --   applicable_periods : jsonb mang ['MONTHLY','YEARLY']
    applicable_plans        JSONB          NULL,
    applicable_periods      JSONB          NULL,
    -- Ma co dung cho luong top-up Partner slot khong.
    applies_to_topup        BOOLEAN        NOT NULL DEFAULT TRUE,

    -- Cua so hieu luc (mirror plan_pricing.valid_from/to). NULL valid_to = vinh vien.
    valid_from              TIMESTAMP      NOT NULL DEFAULT now(),
    valid_to                TIMESTAMP      NULL,

    -- Tong so luot toan he thong (NULL = khong gioi han). Counter tang khi PAID.
    max_redemptions         INTEGER        NULL,
    redeemed_count          INTEGER        NOT NULL DEFAULT 0,

    is_active               BOOLEAN        NOT NULL DEFAULT TRUE,
    note                    VARCHAR(255)   NULL,
    created_by_user_id      INTEGER        NULL,
    created_at              TIMESTAMP      NOT NULL DEFAULT now(),

    CONSTRAINT uc_promo_codes_code UNIQUE (code),
    CONSTRAINT ck_promo_codes_type CHECK (discount_type IN ('PERCENT', 'FIXED')),
    -- PERCENT phai co percent_off trong [0,100]; FIXED phai co it nhat 1 amount_off.
    CONSTRAINT ck_promo_codes_percent_range
        CHECK (percent_off IS NULL OR (percent_off >= 0 AND percent_off <= 100)),
    CONSTRAINT ck_promo_codes_redeemed_nonneg CHECK (redeemed_count >= 0)
);

-- Tra cuu nhanh khi user nhap ma (luong validate / checkout).
CREATE INDEX IF NOT EXISTS ix_promo_codes_code ON promo_codes(code);
-- Admin list theo thoi gian tao.
CREATE INDEX IF NOT EXISTS ix_promo_codes_created ON promo_codes(created_at);
