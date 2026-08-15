package com.moovpark.moovparkbackend.models;

import java.util.List;

/**
 * NavItem — 1 muc menu header/footer (Pha D). Luu thanh mang JSON trong
 * {@code tenant_settings.nav_config} / {@code footer_config} — mirror {@link LayoutSection}
 * (record + JSON column, khong bang rieng).
 *
 * NULL {@code tenant_settings.nav_config} = chua tuy bien → FE tu sinh nav mac dinh qua
 * {@code libs/tenant-nav.ts defaultNav()} (giu nguyen hanh vi hom nay, xem TENANT_TEMPLATE_BUILDER_PLAN §D2).
 *
 * @param id       dinh danh on dinh (uuid, FE sinh luc tao) — khoa cho i18n composite key
 *                 "<id>.label" trong {@code nav_config_i18n}, on dinh qua reorder/kep thay doi.
 * @param label    text nguon (sourceLang) → auto-dich 6 lang.
 * @param type     "page" | "section" | "url" | "group". "group" = menu cha, chi children moi co y nghia.
 * @param target   "programs" (page slug con) | "#tickets" (anchor section) | "https://..." (link ngoai).
 *                 Null khi type="group".
 * @param icon     ten icon lucide — KHONG dich (xem PartnerServiceImpl icon field: Azure pha token lucide).
 * @param desc     dong phu cho mega-menu tile — dich cung label.
 * @param newTab   true = mo tab moi (chi ap dung type="url").
 * @param children chi khac null khi type="group". Toi da 1 cap con (khong long nhau).
 */
public record NavItem(
        String id,
        String label,
        String type,
        String target,
        String icon,
        String desc,
        Boolean newTab,
        List<NavItem> children
) {}
