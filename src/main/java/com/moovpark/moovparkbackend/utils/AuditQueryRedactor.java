package com.moovpark.moovparkbackend.utils;

import java.util.regex.Pattern;

/**
 * Che giá trị các tham số nhạy cảm trong query string trước khi ghi audit log (TC-I-14): bảng audit_logs từng lưu nguyên
 * token đặt lại mật khẩu ({@code /api/auth/confirm-reset-password?token=...}) và các token callback PayPal. Ai đọc được
 * nhật ký audit sẽ dùng lại được token còn hạn. Chỉ che GIÁ TRỊ, giữ tên tham số để nhật ký vẫn cho biết đã gọi gì.
 *
 * <p>Tên chứa từ nhạy cảm rõ ràng (token, secret, password...) bị che ở mọi dạng ({@code access_token}, {@code resetToken});
 * các tên chung chung (code, key, sig, auth) chỉ bị che khi khớp NGUYÊN tên, để {@code keyword} hay {@code classCode}
 * không mất thông tin tìm kiếm trong nhật ký.</p>
 */
public final class AuditQueryRedactor {

    public static final String MASK = "[REDACTED]";

    private static final Pattern SENSITIVE_NAME = Pattern.compile(
            "token|secret|passw|pwd|signature|apikey|api_key|api-key|jwt|otp|payerid|authorization",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern GENERIC_SENSITIVE_NAME = Pattern.compile("^(code|key|sig|auth)$", Pattern.CASE_INSENSITIVE);

    private AuditQueryRedactor() {
    }

    public static String redact(String queryString) {
        if (queryString == null || queryString.isEmpty()) return queryString;
        String[] pairs = queryString.split("&", -1);
        for (int i = 0; i < pairs.length; i++) {
            int eq = pairs[i].indexOf('=');
            if (eq <= 0) continue;
            String name = pairs[i].substring(0, eq);
            if (SENSITIVE_NAME.matcher(name).find() || GENERIC_SENSITIVE_NAME.matcher(name).matches()) {
                pairs[i] = name + "=" + MASK;
            }
        }
        return String.join("&", pairs);
    }
}
