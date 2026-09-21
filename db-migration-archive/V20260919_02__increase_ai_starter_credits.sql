-- Apply the new AI Starter allowance to subscriptions purchased before this release.
UPDATE ai_addon_subscriptions
SET monthly_credits = 2000,
    updated_at = CURRENT_TIMESTAMP
WHERE tier = 'AI_STARTER'
  AND monthly_credits = 1500;
