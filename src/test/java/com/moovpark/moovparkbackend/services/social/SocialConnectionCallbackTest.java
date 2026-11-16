package com.moovpark.moovparkbackend.services.social;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SocialConnectionRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Retest production 16/11, J-272: mã OAuth sai làm Graph trả 4xx — phải ra 400 chứ không phải 500. */
class SocialConnectionCallbackTest {

    @Test
    @DisplayName("J-272: Graph từ chối mã OAuth (HTTP 400) → BusinessException, không lộ lỗi thô của Graph")
    void invalidOAuthCodeBecomesBusinessException() {
        CallerContextService callerContext = mock(CallerContextService.class);
        CallerContext ctx = mock(CallerContext.class);
        when(callerContext.resolve(any())).thenReturn(ctx);
        when(ctx.isRootOwner()).thenReturn(true);
        when(ctx.rootId()).thenReturn(1);
        PartnerRepository partners = mock(PartnerRepository.class);
        when(partners.findById(1)).thenReturn(Optional.of(new Partner()));
        MetaGraphClient meta = mock(MetaGraphClient.class);
        when(meta.exchangeCodeForUserToken("bad-code"))
                .thenThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request",
                        org.springframework.http.HttpHeaders.EMPTY, "{\"error\":{\"message\":\"Invalid verification code\"}}".getBytes(),
                        java.nio.charset.StandardCharsets.UTF_8));

        var service = new SocialConnectionServiceImpl(mock(SocialConnectionRepository.class), partners, callerContext,
                meta, mock(TokenCipher.class));

        assertThatThrownBy(() -> service.handleCallback(new User(), "bad-code"))
                .isInstanceOf(BusinessException.class);
    }
}
