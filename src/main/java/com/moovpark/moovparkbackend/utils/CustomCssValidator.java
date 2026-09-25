package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

/**
 * CustomCssValidator — rào chắn server-side cho {@code tenant_settings.custom_css}.
 *
 * WHY validate o BE (khong chi FE textarea)? → customCss duoc inject THO vao
 * {@code <style dangerouslySetInnerHTML>} tren MOI trang public cua subdomain
 * (page.tsx + 14 route trang con) — public surface, khong phai admin-only. Cung
 * muc rui ro da duoc ghi nhan o NavConfigValidator/ContentBlockValidator nhung
 * chua tung co validator rieng cho customCss.
 *
 * WHY chan tuyet doi ky tu '&lt;' thay vi sanitize/escape?
 *   → CSS hop le KHONG BAO GIO can ky tu nay. Chuoi "&lt;/style&gt;&lt;script&gt;..."
 *     thoat khoi the &lt;style&gt; bao quanh, chay JS tuy y tren domain
 *     *.moovpark.com — cookie access_token (khong HttpOnly, domain=.moovpark.com,
 *     xem cookie.utils.ts) doc duoc tu context do. Chan tai nguon (ghi) ret hon
 *     escape luc doc (nhieu render site phai sua dung).
 */
public final class CustomCssValidator {

    private static final int MAX_LENGTH = 20_000;

    private CustomCssValidator() {}

    public static void validate(String css) {
        if (css == null || css.isBlank()) return;
        if (css.length() > MAX_LENGTH) {
            throw new BusinessException("Custom CSS is too long (maximum " + MAX_LENGTH + " characters)");
        }
        if (css.indexOf('<') >= 0) {
            throw new BusinessException(
                    "Custom CSS must not contain the '<' character — valid CSS never needs it.");
        }
    }
}
