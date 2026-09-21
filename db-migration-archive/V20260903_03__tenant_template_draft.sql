-- Template selection follows the same preview/publish workflow as layout,
-- navigation and landing copy. The JSON document also carries optional default
-- theme values so switching template never changes live colours before publish.
ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS template_draft TEXT;

COMMENT ON COLUMN tenant_settings.template_draft IS
    'Template and optional default theme values waiting for preview/publish';
