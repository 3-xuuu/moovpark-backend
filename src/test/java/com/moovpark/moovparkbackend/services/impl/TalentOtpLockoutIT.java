package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TalentOtpCode;
import com.moovpark.moovparkbackend.repositories.TalentOtpCodeRepository;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Mã sai phải được đếm và commit, để mã bị khoá sau 5 lần. Không {@code @Transactional}: cần commit thật. */
@SpringBootTest
@ActiveProfiles("test")
class TalentOtpLockoutIT {

    @Autowired TalentAuthService auth;
    @Autowired TalentOtpCodeRepository codes;

    @Test
    void fiveWrongCodesLockEvenTheRightOne() {
        String email = "otp-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        TalentOtpCode otp = codes.save(TalentOtpCode.builder()
                .email(email).code("123456").expiresAt(LocalDateTime.now().plusMinutes(10)).build());
        try {
            for (int i = 0; i < 5; i++) {
                assertThatThrownBy(() -> auth.verifyOtp(email, "000000")).isInstanceOf(BusinessException.class);
            }

            assertThat(codes.findById(otp.getId()).orElseThrow().getAttemptCount()).isEqualTo(5);
            assertThatThrownBy(() -> auth.verifyOtp(email, "123456"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Too many attempts");
        } finally {
            codes.deleteById(otp.getId());
        }
    }
}
