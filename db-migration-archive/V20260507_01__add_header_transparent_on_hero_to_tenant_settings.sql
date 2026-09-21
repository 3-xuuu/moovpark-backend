-- =============================================================================
-- MoovPark — Migration: Add headerTransparentOnHero to tenant_settings
-- Target DB: PostgreSQL
-- =============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS header_transparent_on_hero BOOLEAN NULL;
