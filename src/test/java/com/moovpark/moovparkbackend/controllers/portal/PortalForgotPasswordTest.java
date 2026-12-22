package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.impl.PasswordGeneratorServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Anyone who knows an email can trigger a reset, so the emailed password must not follow a pattern. */
class PortalForgotPasswordTest {

    @Test
    void temporaryPasswordIsLongAndHasNoKnownPrefix() {
        var investments = mock(InvestmentRepository.class);
        var emails = mock(EmailService.class);
        when(investments.findByEmail("an@example.com")).thenReturn(Optional.of(new Investment()));
        var controller = new PortalAuthController(mock(AuthenticationManager.class), investments, mock(JwtService.class),
                mock(PasswordEncoder.class), emails, new PasswordGeneratorServiceImpl());

        controller.forgotPassword(new PortalAuthController.ForgotPasswordRequest("an@example.com"));

        var password = ArgumentCaptor.forClass(String.class);
        verify(emails).sendNewAccountEmail(anyString(), anyString(), password.capture(), eq("INVESTOR"));
        assertEquals(14, password.getValue().length());
        assertFalse(password.getValue().startsWith("MoovPark"));
    }
}
