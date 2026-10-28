package com.moovpark.moovparkbackend.services.crm;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * Xác thực chữ ký webhook theo chuẩn Svix (Resend dùng Svix): header {@code svix-id}, {@code svix-timestamp},
 * {@code svix-signature}.
 *
 * <p>Cách ký: HMAC-SHA256 trên chuỗi {@code "<id>.<timestamp>.<body thô>"}, khoá là phần base64 sau tiền tố
 * {@code whsec_} của secret (đã giải mã base64, KHÔNG dùng chuỗi secret trần), kết quả mã hoá base64. Header chữ ký
 * có thể chứa nhiều chữ ký cách nhau dấu cách, mỗi cái dạng {@code v1,<base64>} — đúng một cái khớp là đủ.</p>
 *
 * <p>Hai thứ dễ sai: (1) phải ký trên body THÔ như nhận được, parse JSON rồi dựng lại là sai chữ ký;
 * (2) phải kiểm timestamp để chặn replay — chữ ký đúng nhưng cũ thì vẫn bị từ chối.</p>
 */
public final class SvixSignatureVerifier {

    private static final String HMAC = "HmacSHA256";
    private static final String SECRET_PREFIX = "whsec_";
    private static final String VERSION = "v1";

    private SvixSignatureVerifier() {}

    public static boolean verify(String svixId, String svixTimestamp, String signatureHeader, String rawBody,
                                 String secret, Duration tolerance, Instant now) {
        if (isBlank(svixId) || isBlank(svixTimestamp) || isBlank(signatureHeader) || rawBody == null || isBlank(secret)) {
            return false;
        }
        long timestampSeconds;
        try {
            timestampSeconds = Long.parseLong(svixTimestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        Duration age = Duration.between(Instant.ofEpochSecond(timestampSeconds), now).abs();
        if (age.compareTo(tolerance) > 0) {
            return false;
        }

        byte[] expected;
        try {
            expected = sign(svixId + "." + svixTimestamp.trim() + "." + rawBody, secret);
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            // Secret không phải base64 hợp lệ, hoặc JCA lỗi: coi như không xác thực được.
            return false;
        }

        boolean match = false;
        for (String part : signatureHeader.trim().split("\\s+")) {
            int comma = part.indexOf(',');
            if (comma <= 0 || !VERSION.equals(part.substring(0, comma))) continue;
            byte[] candidate;
            try {
                candidate = Base64.getDecoder().decode(part.substring(comma + 1));
            } catch (IllegalArgumentException e) {
                continue;
            }
            // Không thoát sớm: so sánh mọi chữ ký bằng hàm hằng thời gian, để không rò rỉ chữ ký nào gần đúng.
            match |= MessageDigest.isEqual(expected, candidate);
        }
        return match;
    }

    /** Công khai để test tự ký một payload mẫu. */
    public static byte[] sign(String signedContent, String secret) throws GeneralSecurityException {
        String encoded = secret.startsWith(SECRET_PREFIX) ? secret.substring(SECRET_PREFIX.length()) : secret;
        byte[] key = Base64.getDecoder().decode(encoded);
        Mac mac = Mac.getInstance(HMAC);
        mac.init(new SecretKeySpec(key, HMAC));
        return mac.doFinal(signedContent.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
