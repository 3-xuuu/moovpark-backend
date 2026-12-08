package com.moovpark.moovparkbackend.utils;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * SlugValidator — validate user-supplied subdomain slug.
 *
 * WHY tach khoi SlugGenerator?
 *   -> SlugGenerator (auto) va Validator (user input) co contract khac nhau:
 *      - Generator: lenient, normalize moi thu thanh slug "tot nhat co the".
 *      - Validator: strict, reject khong hop le. User phai input dung format,
 *        khong duoc auto-fix vi se khac voi gi ho thay tren UI.
 *
 * RULES (DNS-safe + brand-safe):
 *   1. Length 3..30 ky tu.
 *   2. Charset: a-z, 0-9, hyphen.
 *   3. Khong bat dau hoac ket thuc bang hyphen.
 *   4. Khong chua double hyphen "--".
 *   5. Khong nam trong reserved list (tranh chiem subdomain he thong).
 */
public final class SlugValidator {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 30;

    /**
     * Reserved subdomain — block tranh user chiem cac route he thong.
     * Mo rong khi them service moi (vd: cdn, status, billing...).
     *
     * WHY khong dung whitelist?
     *   -> Reserved la finite set; user-pickable la infinite. Blacklist hop ly.
     */
    private static final Set<String> RESERVED = Set.of(
            // Core platform
            "admin", "api", "app", "apps", "moovpark", "www", "root",
            "f", // /f/<slug> = form công khai của CRM (Phase F); static route che mất slug này, và slug tối thiểu 3 ký tự nên chỉ là phòng thủ
            // Common service routes
            "auth", "login", "logout", "register", "signup", "signin",
            "dashboard", "settings", "account", "profile",
            "billing", "payment", "subscription", "checkout", "invoice",
            "support", "help", "docs", "doc", "blog", "news",
            "cms", // cms.moovpark.com = WordPress headless cua blog marketing (DNS A rieng, khong qua Vercel)
            // Email/comm
            "mail", "email", "smtp", "imap", "pop", "webmail",
            // Marketing/site
            "home", "about", "contact", "partners", "pricing", "terms", "privacy",
            "templates", // /templates = trang demo template công khai (§9.5), static route sẽ che mất slug này
            // Status / monitoring
            "status", "ping", "health", "metrics",
            // CDN / infra
            "cdn", "static", "assets", "img", "images", "media", "files", "upload",
            "test", "staging", "dev", "prod", "production", "preview"
    );

    /** a-z, 0-9, hyphen; khong bat dau/ket thuc bang hyphen. */
    private static final Pattern FORMAT = Pattern.compile(
            "^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$"
    );

    private SlugValidator() { /* utility */ }

    /**
     * @return null neu valid, hoac error message neu invalid.
     *
     * WHY return String thay vi throw?
     *   -> Validator dung trong 2 context: (1) check-availability endpoint can
     *      tra ly do cho UI, (2) assign-slug throw BusinessException. Message
     *      dung chung -> caller quyet dinh throw hay tra ve.
     */
    public static String validate(String slug) {
        if (slug == null || slug.isBlank()) {
            return "Slug must not be empty";
        }
        String s = slug.trim().toLowerCase();
        if (s.length() < MIN_LENGTH) {
            return "Slug must be at least " + MIN_LENGTH + " characters";
        }
        if (s.length() > MAX_LENGTH) {
            return "Slug must be at most " + MAX_LENGTH + " characters";
        }
        if (s.contains("--")) {
            return "Slug must not contain consecutive hyphens";
        }
        if (!FORMAT.matcher(s).matches()) {
            return "Slug can only contain lowercase letters, numbers, and hyphens (not at edges)";
        }
        if (RESERVED.contains(s)) {
            return "This slug is reserved by the platform. Please choose another.";
        }
        return null;
    }

    /** Normalize input: trim + lowercase. Khong replace ky tu khac (de validate reject). */
    public static String normalize(String slug) {
        return slug == null ? "" : slug.trim().toLowerCase();
    }

    public static boolean isReserved(String slug) {
        return slug != null && RESERVED.contains(slug.trim().toLowerCase());
    }
}
