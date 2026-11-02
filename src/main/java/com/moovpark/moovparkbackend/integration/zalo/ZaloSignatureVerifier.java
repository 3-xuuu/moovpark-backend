package com.moovpark.moovparkbackend.integration.zalo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Kiểm chữ ký webhook Zalo OA: header {@code X-ZEvent-Signature} = {@code mac=<hex>} với
 * {@code hex = sha256(appId + rawBody + timestamp + oaSecretKey)}.
 *
 * <p>CHƯA kiểm với Zalo thật: công thức lấy từ nhiều mã nguồn cộng đồng nhất quán với nhau, không phải từ tài liệu chính thức
 * (trang developers.zalo.me không tải được nội dung). Phải thử với một webhook thật trước khi bật trên prod.</p>
 *
 * <p>Kiểm so sánh hằng thời gian, và từ chối khi {@code timestamp} lệch quá {@code tolerance} (chống phát lại). Thiếu secret
 * thì luôn từ chối: không bao giờ "tạm chấp nhận không ký".</p>
 */
public final class ZaloSignatureVerifier {

    private ZaloSignatureVerifier() {
    }

    /**
     * @param timestampMillis giá trị {@code timestamp} trong body (mili giây từ epoch, dạng chữ đúng như Zalo gửi: nó nằm
     *                        trong chuỗi được ký nên không được định dạng lại)
     */
    public static boolean verify(String appId, String oaSecret, String rawBody, String timestampMillis, String header,
                                 Duration tolerance, Instant now) {
        if (isBlank(appId) || isBlank(oaSecret) || rawBody == null || isBlank(timestampMillis) || isBlank(header)) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestampMillis.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(now.toEpochMilli() - ts) > tolerance.toMillis()) {
            return false;
        }
        String given = header.trim();
        if (given.regionMatches(true, 0, "mac=", 0, 4)) {
            given = given.substring(4);
        }
        String expected = sha256Hex(appId + rawBody + timestampMillis.trim() + oaSecret);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), given.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 luôn có trong JDK", e);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
