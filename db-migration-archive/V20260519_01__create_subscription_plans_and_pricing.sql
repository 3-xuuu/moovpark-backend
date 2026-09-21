-- ============================================================================
-- V20260519_01: Dynamic pricing schema — subscription_plans + plan_pricing.
-- (Converted to PostgreSQL syntax)
-- ============================================================================

CREATE TABLE IF NOT EXISTS subscription_plans (
    id              SERIAL PRIMARY KEY,
    code            VARCHAR(50)   NOT NULL,
    display_name    VARCHAR(100)  NOT NULL,
    min_partners    INT           NOT NULL DEFAULT 1,
    is_purchasable  BOOLEAN       NOT NULL DEFAULT TRUE,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    sort_order      INT           NOT NULL DEFAULT 0,
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NULL,
    CONSTRAINT UC_subscription_plans_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS plan_pricing (
    id                         SERIAL PRIMARY KEY,
    plan_id                    INT           NOT NULL,
    base_price_vnd             BIGINT        NOT NULL DEFAULT 0,
    base_price_sgd_cents       BIGINT        NOT NULL DEFAULT 0,
    extra_partner_price_vnd    BIGINT        NOT NULL DEFAULT 0,
    extra_partner_price_sgd_cents BIGINT     NOT NULL DEFAULT 0,
    discount_percent           DECIMAL(5,2)  NOT NULL DEFAULT 0,
    valid_from                 TIMESTAMP     NOT NULL,
    valid_to                   TIMESTAMP     NULL,
    note                       VARCHAR(255)  NULL,
    created_by_user_id         INT           NULL,
    created_at                 TIMESTAMP     NOT NULL DEFAULT NOW(),
    CONSTRAINT FK_plan_pricing_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans(id),
    CONSTRAINT CK_plan_pricing_discount CHECK (discount_percent >= 0 AND discount_percent <= 100),
    CONSTRAINT CK_plan_pricing_valid_range CHECK (valid_to IS NULL OR valid_to > valid_from)
);

CREATE INDEX IF NOT EXISTS IX_plan_pricing_plan_active
    ON plan_pricing(plan_id, valid_from DESC)
    INCLUDE (valid_to, base_price_vnd, base_price_sgd_cents,
             extra_partner_price_vnd, extra_partner_price_sgd_cents,
             discount_percent);


DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='invoice_subscriptions' AND column_name='pricing_id'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD COLUMN pricing_id              INT           NULL,
            ADD COLUMN unit_price_vnd          BIGINT        NULL,
            ADD COLUMN unit_price_sgd_cents    BIGINT        NULL,
            ADD COLUMN extra_partner_price_vnd BIGINT        NULL,
            ADD COLUMN extra_partner_price_sgd_cents BIGINT  NULL,
            ADD COLUMN partner_quota           INT           NULL,
            ADD COLUMN discount_percent        DECIMAL(5,2)  NULL;
    END IF;
END$$;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_invoice_subscriptions_pricing'
          AND table_name = 'invoice_subscriptions'
    ) THEN
        ALTER TABLE invoice_subscriptions
            ADD CONSTRAINT fk_invoice_subscriptions_pricing
            FOREIGN KEY (pricing_id) REFERENCES plan_pricing(id);
    END IF;
END$$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='partners' AND column_name='partner_type'
    ) THEN
        EXECUTE '
            UPDATE partners
            SET plan_name         = ''Enterprise'',
                is_trial          = false,
                trial_start_date  = NULL,
                trial_end_date    = NULL,
                subscription_expiry = NULL
            WHERE partner_type = ''COMPLEX''
              AND (plan_name IS NULL OR plan_name <> ''Enterprise'');
        ';
    END IF;
END$$;
