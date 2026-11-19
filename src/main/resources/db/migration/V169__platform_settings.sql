-- TC-H-04: platform admins can persist feature-flag overrides instead of editing
-- server env and redeploying. Missing key = use the env/default value.
CREATE TABLE IF NOT EXISTS platform_settings (
    setting_key varchar(80) PRIMARY KEY,
    setting_value text NOT NULL,
    updated_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by_user_id integer
);
