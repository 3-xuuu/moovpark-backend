package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrmQuoteTokenServiceTest {

    @Test
    @DisplayName("Token báo giá: ký/verify đúng, sửa token thì hỏng; thiếu khoá thì từ chối tạo link")
    void tokenRoundTripAndMissingSecret() {
        CrmQuoteTokenService tokens = new CrmQuoteTokenService("quote-secret", "", "https://api.example.test/");
        String token = tokens.token(42);
        assertEquals(42, tokens.verify(token).orElseThrow());
        assertTrue(tokens.url(token).endsWith("/api/crm/quotes/public/" + token));
        assertFalse(tokens.verify(token + "x").isPresent());

        CrmQuoteTokenService noSecret = new CrmQuoteTokenService("", "", "https://api.example.test");
        assertThrows(BusinessException.class, () -> noSecret.token(42));
        assertFalse(noSecret.verify(token).isPresent());
    }
}
