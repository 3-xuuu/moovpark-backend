package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.repositories.TalentOtpCodeRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** T-1.1-1b: thư OTP mang đúng thương hiệu "Moov Talent". */
class TalentOtpBrandTest {

    @Test
    void theLoginCodeEmailSaysMoovTalent() {
        var codes = mock(TalentOtpCodeRepository.class);
        var email = mock(EmailService.class);
        when(codes.findTopByEmailAndCreatedAtAfterOrderByCreatedAtDesc(any(), any())).thenReturn(Optional.empty());

        new TalentAuthServiceImpl(codes, mock(TalentProfileRepository.class), email, mock(JwtService.class))
                .requestOtp("an@example.com");

        var body = ArgumentCaptor.forClass(String.class);
        verify(email).sendEmail(eq("an@example.com"), eq("Your Moov Talent login code"), body.capture());
        assertThat(body.getValue()).contains("Moov Talent").doesNotContain("Moov Network");
    }
}
