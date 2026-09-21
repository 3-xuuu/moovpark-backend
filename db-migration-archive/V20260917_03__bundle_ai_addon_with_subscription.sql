ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS ai_addon_tier VARCHAR(20);

COMMENT ON COLUMN invoice_subscriptions.ai_addon_tier IS
    'Optional AI tier activated atomically when a subscription upgrade invoice is paid.';
