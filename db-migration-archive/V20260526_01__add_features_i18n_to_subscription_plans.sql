ALTER TABLE subscription_plans
ADD COLUMN IF NOT EXISTS features_i18n JSONB NOT NULL DEFAULT '{}'::jsonb;
