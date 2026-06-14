package com.moovpark.moovparkbackend.models;

/**
 * LayoutSection — 1 phan tu cau hinh layout landing page (L1).
 *
 * <p>Tenant tu sap xep thu tu + bat/tat cac section co san cua template.
 * Luu thanh mang JSON trong {@code tenant_settings.layout_config} — mirror
 * {@link BankAccount} (record + JSON column, khong bang rieng).</p>
 *
 * @param key     dinh danh section (vd "programs", "teachers", "faq") — phai khop
 *                voi key ma template FE biet render. Key la khoa BE↔FE.
 * @param enabled false = an section khoi landing (van giu trong config de bat lai).
 *
 * <p>WHY khong luu thu tu bang field 'order'? → Thu tu = thu tu phan tu trong mang.
 * Mang da co thu tu tu nhien → them field order la du thua (DRY) va de lech.</p>
 */
public record LayoutSection(
        String key,
        boolean enabled
) {}
