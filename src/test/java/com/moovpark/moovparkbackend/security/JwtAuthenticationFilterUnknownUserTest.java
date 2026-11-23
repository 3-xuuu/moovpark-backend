package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Token hợp lệ của loại tài khoản KHÁC (parent/investor/affiliate...) gửi vào chain dùng
 * UserDetailsService riêng: tra username thất bại phải là 401, không phải 500.
 * Retest production 16/11 (TC-J-023/059/227..240): 500 "Authentication error." khi sai vai trò.
 */
class JwtAuthenticationFilterUnknownUserTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validTokenOfUnknownAccountTypeIsRejectedWith401() throws Exception {
        JwtService jwtService = mock(JwtService.class);
        UserDetailsService userDetailsService = mock(UserDetailsService.class);
        when(jwtService.extractUsername("tok")).thenReturn("parent@example.com");
        when(jwtService.isAccessToken("tok")).thenReturn(true);
        when(userDetailsService.loadUserByUsername("parent@example.com"))
                .thenThrow(new UsernameNotFoundException("not an investor"));
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                jwtService, userDetailsService, new ObjectMapper(), mock(StaffRepository.class),
                new AuthCookieService(false, "", true, "Lax"));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/portal/documents");
        request.addHeader("Authorization", "Bearer tok");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain, never()).doFilter(any(), any());
    }
}
