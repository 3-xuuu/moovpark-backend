-- =============================================================================
-- MoovPark — Migration: Add headerTransparentOnHero to tenant_settings
-- =============================================================================

IF NOT EXISTS (
    SELECT 1 FROM sys.columns 
    WHERE object_id = OBJECT_ID('tenant_settings') 
    AND name = 'header_transparent_on_hero'
)
BEGIN
    ALTER TABLE tenant_settings
    ADD header_transparent_on_hero BIT NULL;
END;
GO
