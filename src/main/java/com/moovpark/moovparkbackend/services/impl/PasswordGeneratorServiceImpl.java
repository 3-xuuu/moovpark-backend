package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.PasswordGeneratorService;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/**
 * PasswordGeneratorService — tập trung hóa logic sinh mật khẩu ngẫu nhiên.
 *
 * WHY tách riêng thành Service thay vì static util:
 *   - C# có 2 copies của cùng logic (KidsmoovController + MoovPassController)
 *   - Tách ra để DRY, dễ test, dễ thay thế bằng stronger algorithm sau này
 *
 * WHY SecureRandom thay vì new Random():
 *   - C# new Random() không cryptographically secure
 *   - SecureRandom là cryptographic PRNG — bắt buộc cho password generation
 */
@Service
public class PasswordGeneratorServiceImpl implements PasswordGeneratorService {

    private static final String UPPER    = "ABCDEFGHJKLMNOPQRSTUVWXYZ";
    private static final String LOWER    = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS   = "0123456789";
    private static final String SPECIAL  = "!@#$%^&*()_-+=<>?";
    private static final String ALL      = UPPER + LOWER + DIGITS + SPECIAL;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Tạo mật khẩu đảm bảo: ≥1 uppercase, ≥1 lowercase, ≥1 digit, ≥1 special char.
     * Tương đương C# GenerateSecurePassword(length) trong AuthController + KidsmoovController.
     *
     * @param length độ dài mật khẩu (min 8, mặc định 10)
     */
    public String generate(int length) {
        if (length < 8) length = 8;

        char[] chars = new char[length];

        // Bắt buộc mỗi loại ít nhất 1 ký tự — giống C# logic
        chars[0] = UPPER.charAt(secureRandom.nextInt(UPPER.length()));
        chars[1] = LOWER.charAt(secureRandom.nextInt(LOWER.length()));
        chars[2] = DIGITS.charAt(secureRandom.nextInt(DIGITS.length()));
        chars[3] = SPECIAL.charAt(secureRandom.nextInt(SPECIAL.length()));

        for (int i = 4; i < length; i++) {
            chars[i] = ALL.charAt(secureRandom.nextInt(ALL.length()));
        }

        // Shuffle để tránh pattern đoán được (tương đương .OrderBy(_ => rnd.Next()))
        for (int i = length - 1; i > 0; i--) {
            int j = secureRandom.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }

        return new String(chars);
    }

    /** Shortcut với độ dài mặc định 10 (C# default là 10 trong AuthController). */
    public String generate() {
        return generate(10);
    }
}
