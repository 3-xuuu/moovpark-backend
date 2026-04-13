package com.moovpark.moovparkbackend.utils;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * SlugGenerator — chuyển name (có dấu tiếng Việt) thành slug URL-safe.
 *
 * WHY static utility thay vì @Component?
 * -> Pure function, không cần DI, không có state. Static method gọi nhanh,
 *    tránh Spring overhead cho 1 method nhỏ.
 *
 * Ví dụ:
 *   "Kidsmoov Hà Nội" -> "kidsmoov-ha-noi"
 *   "Trung Tâm ABC"    -> "trung-tam-abc"
 */
public final class SlugGenerator {

    private static final Pattern NON_LATIN = Pattern.compile("[^\\w-]");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s]+");
    private static final Pattern MULTIPLE_DASH = Pattern.compile("-{2,}");
    private static final Pattern EDGES_DASH = Pattern.compile("^-|-$");

    private SlugGenerator() { /* prevent instantiation */ }

    /**
     * Chuyển input thành slug URL-safe.
     * Thêm suffix số (ví dụ "kidsmoov-2") nếu cần unique (do caller xử lý).
     */
    public static String toSlug(String input) {
        if (input == null || input.isBlank()) return "";

        // 1. Normalize Unicode: "Hà" -> "Ha" + combining mark
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace("đ", "d").replace("Đ", "d");

        // 2. Whitespace → dash, lowercase
        String slug = WHITESPACE.matcher(normalized.trim().toLowerCase()).replaceAll("-");

        // 3. Loại bỏ ký tự không phải word/dash
        slug = NON_LATIN.matcher(slug).replaceAll("");

        // 4. Dedup multiple dashes + strip edge dashes
        slug = MULTIPLE_DASH.matcher(slug).replaceAll("-");
        slug = EDGES_DASH.matcher(slug).replaceAll("");

        return slug;
    }
}
