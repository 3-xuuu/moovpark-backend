package com.moovpark.moovparkbackend.models;

/**
 * Lua chon template dang cho xuat ban.
 *
 * <p>Cac field theme chi co gia tri khi {@code applyDefaults=true}. Luu chung
 * trong mot JSON document de template + bang mau duoc preview, publish va discard
 * nhu mot thay doi nguyen tu, tranh template chua publish nhung mau da len live.</p>
 */
public record TenantTemplateDraft(
        String templateKey,
        Boolean applyDefaults,
        String primaryColor,
        String secondaryColor,
        String accentColor,
        String paleColor,
        String headerColor,
        String headerTextColor,
        Boolean headerTransparentOnHero,
        String footerColor,
        String footerTextColor,
        String sectionColor,
        String sectionDarkColor,
        String sectionAltColor,
        String bodyTextColor,
        String headingColor,
        String linkColor,
        String mutedTextColor,
        String buttonColor,
        String buttonTextColor,
        String ctaButtonColor,
        String ctaButtonTextColor,
        String fontFamily,
        String headingFontFamily,
        String fontScale,
        String borderRadius,
        String logoSize,
        String heroOverlayColor,
        Integer heroOverlayOpacity
) {}
