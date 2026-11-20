package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentClassToken;
import com.moovpark.moovparkbackend.repositories.TalentClassTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Token quản lý lớp của phụ huynh. 32 byte ngẫu nhiên (base64url), DB chỉ giữ SHA-256 nên lộ DB không lộ link. Mỗi email
 * gửi phụ huynh phát token mới (token thô không lưu được để gửi lại); mọi token còn hạn cùng quyền trên một lớp.
 */
@Service
@RequiredArgsConstructor
public class TalentClassTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TalentClassTokenRepository tokens;

    /** Hạn token: dài hơn đời lớp (30 ngày) để phụ huynh còn xoá dữ liệu được sau khi lớp hết hạn. */
    @Value("${app.talent.class-token-days:45}")
    private int tokenDays;

    /** @return token thô — chỉ đưa vào thư, không lưu, không log. */
    @Transactional
    public String issue(Integer classId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(TalentClassToken.builder().classId(classId).tokenHash(hash(raw))
                .expiresAt(LocalDateTime.now().plusDays(tokenDays)).build());
        return raw;
    }

    /** @return id lớp của token còn hạn; token sai / hết hạn → 404 (không phân biệt, không gợi ý). */
    @Transactional(readOnly = true)
    public Integer resolveClassId(String raw) {
        if (raw == null || raw.length() < 20 || raw.length() > 100) throw invalid();
        TalentClassToken token = tokens.findByTokenHash(hash(raw)).orElseThrow(TalentClassTokenService::invalid);
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) throw invalid();
        return token.getClassId();
    }

    static ResourceNotFoundException invalid() {
        return new ResourceNotFoundException("This link is invalid or has expired.");
    }

    static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
