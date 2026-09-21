-- Flexible Professional add-ons: Website + custom domain and Talent Network.
-- Entitlements live at the root tenant so every branch inherits the same state.

CREATE TABLE IF NOT EXISTS flexible_addon_subscriptions (
    id                          SERIAL PRIMARY KEY,
    root_partner_id             INTEGER NOT NULL REFERENCES partners(id),
    addon_code                  VARCHAR(40) NOT NULL,
    status                      VARCHAR(20) NOT NULL,
    source                      VARCHAR(20) NOT NULL,
    started_at                  TIMESTAMP NOT NULL,
    trial_ends_at               TIMESTAMP NULL,
    current_period_end          TIMESTAMP NULL,
    cancel_at_period_end        BOOLEAN NOT NULL DEFAULT false,
    renewal_terms_accepted      BOOLEAN NOT NULL DEFAULT false,
    renewal_terms_accepted_at   TIMESTAMP NULL,
    terms_version               VARCHAR(40) NULL,
    created_at                  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uc_flexible_addon_root_code UNIQUE (root_partner_id, addon_code),
    CONSTRAINT ck_flexible_addon_code
        CHECK (addon_code IN ('WEBSITE_CUSTOM_DOMAIN', 'TALENT_NETWORK')),
    CONSTRAINT ck_flexible_addon_status
        CHECK (status IN ('TRIALING', 'ACTIVE', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_flexible_addon_source
        CHECK (source IN ('SELF_SERVE', 'BUNDLED', 'GRANDFATHERED', 'CONTRACT'))
);

CREATE INDEX IF NOT EXISTS ix_flexible_addon_active
    ON flexible_addon_subscriptions(root_partner_id, addon_code, status, current_period_end);

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS flexible_addon_codes VARCHAR(160) NULL;

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS addon_code VARCHAR(40) NULL;

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS talent_renewal_terms_accepted BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS talent_terms_version VARCHAR(40) NULL;

ALTER TABLE invoice_subscriptions DROP CONSTRAINT IF EXISTS ck_invoice_sub_purchase_type;
ALTER TABLE invoice_subscriptions ADD CONSTRAINT ck_invoice_sub_purchase_type
    CHECK (purchase_type IN (
        'UPGRADE', 'TOP_UP', 'TOP_UP_STUDENT', 'AI_ADDON', 'AI_CREDIT_PACK', 'FLEX_ADDON'
    ));

-- Preserve the Talent access existing paid tenants already had before this
-- release. Their launch offer runs for 12 months from deployment. We do not
-- record renewal consent on their behalf; renewal therefore needs an explicit
-- payment confirmation when the free period ends.
INSERT INTO flexible_addon_subscriptions (
    root_partner_id, addon_code, status, source, started_at, trial_ends_at,
    current_period_end, cancel_at_period_end, renewal_terms_accepted,
    terms_version, created_at, updated_at
)
SELECT p.id, 'TALENT_NETWORK', 'TRIALING', 'GRANDFATHERED',
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '12 months',
       CURRENT_TIMESTAMP + INTERVAL '12 months', false, false,
       'talent-launch-2026-09', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM partners p
WHERE p.parent_id IS NULL
  AND p.is_trial IS NOT TRUE
  AND p.plan_name IN ('Professional', 'Hyper License', 'Enterprise')
  AND (p.plan_name IN ('Hyper License', 'Enterprise')
       OR p.subscription_expiry IS NULL
       OR p.subscription_expiry > CURRENT_TIMESTAMP)
ON CONFLICT (root_partner_id, addon_code) DO NOTHING;
