package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AuthRequests.CheckInRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LoginAttemptLimiter;
import com.moovpark.moovparkbackend.services.MoovPassService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * TC-I-07: lượt quét bị luật nghiệp vụ từ chối (học viên hết buổi và quá hạn nợ) từng bị controller gom thành 500
 * "Internal server error" (22.681 lượt trong bài test tải). Đó là lỗi của yêu cầu: 409 kèm đúng thông điệp.
 */
class AuthCheckInBusinessRuleTest {

    @Test
    @SuppressWarnings("unchecked")
    void businessRuleRejectionIsA409WithTheRealMessage() {
        var moovPassService = mock(MoovPassService.class);
        var callerContextService = mock(CallerContextService.class);
        User user = User.builder().id(1).username("gate@example.test").password("x").build();
        when(callerContextService.resolve(user)).thenReturn(
                new CallerContext(10, 10, true, 55, StaffRole.RECEPTION, false, "Center", "Center"));
        when(moovPassService.checkIn(any(), anyInt(), any())).thenThrow(new BusinessException(
                "The student has used all paid sessions and reached the debt limit; top up before attending."));
        var controller = new AuthController(mock(AuthService.class), moovPassService, mock(PasswordEncoder.class),
                callerContextService, mock(LoginAttemptLimiter.class), mock(ClientIpResolver.class),
                mock(com.moovpark.moovparkbackend.security.AuthCookieService.class),
                mock(com.moovpark.moovparkbackend.security.JwtService.class));

        var response = controller.checkIn(new CheckInRequest("KEY-1", 55, null), user);

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertThat(body).containsEntry("success", false).containsEntry("errorCode", "BUSINESS_RULE");
        assertThat((String) body.get("message")).contains("debt limit");
    }
}
