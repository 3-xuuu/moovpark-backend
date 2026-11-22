package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.services.AuditLogService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * P1-10 (docs/security/ROLE-FIX-LOG.md) — {@link AuditLogFilter} giờ ghi cả GET có JWT
 * hợp lệ, kèm query string, không chỉ POST/PUT/PATCH/DELETE như trước.
 *
 * <p>Unit test thuần (không Spring context, mirror {@code GlobalExceptionHandlerTest}) —
 * mock {@link JwtService}/{@link AuditLogService}, gọi qua {@code doFilter} public kế
 * thừa từ {@link org.springframework.web.filter.OncePerRequestFilter} (tự gọi
 * {@code doFilterInternal} bên trong), dùng {@code MockHttpServletRequest}/
 * {@code MockHttpServletResponse} thay vì dây nối MockMvc/HTTP thật — mục tiêu là khoá
 * HÀNH VI CỦA FILTER (method nào được log, có kèm query string không, request không JWT
 * có bị bỏ qua không), không phải route thật.</p>
 */
@ExtendWith(MockitoExtension.class)
class AuditLogFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private FilterChain filterChain;

    private final AuditLogFilter filter() {
        return new AuditLogFilter(jwtService, auditLogService);
    }

    @Test
    void get_withValidJwt_logsWithQueryString() throws Exception {
        when(jwtService.extractUsername("good")).thenReturn("alice");
        when(jwtService.extractRole("good")).thenReturn("CENTER");
        when(jwtService.extractPartnerId("good")).thenReturn(5);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/certificates");
        request.setQueryString("partnerId=7");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);

        filter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verify(auditLogService).record(
                eq("alice"), eq("CENTER"), eq(5),
                eq("GET"), eq("/api/certificates"), eq("partnerId=7"),
                eq(200), any(), isNull());
    }

    @Test
    void get_withValidJwt_noQueryString_recordsNullQueryString() throws Exception {
        when(jwtService.extractUsername("good")).thenReturn("alice");
        when(jwtService.extractRole("good")).thenReturn("CENTER");
        when(jwtService.extractPartnerId("good")).thenReturn(5);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/certificates");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);

        filter().doFilter(request, response, filterChain);

        verify(auditLogService).record(
                eq("alice"), eq("CENTER"), eq(5),
                eq("GET"), eq("/api/certificates"), isNull(),
                eq(200), any(), isNull());
    }

    @Test
    void get_withoutJwt_doesNotLog_butStillProceeds() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/certificates");
        request.setQueryString("partnerId=7");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(auditLogService);
    }

    @Test
    void get_invalidJwt_doesNotLog_butStillProceeds() throws Exception {
        when(jwtService.extractUsername("bad")).thenThrow(new RuntimeException("expired"));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/certificates");
        request.addHeader("Authorization", "Bearer bad");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(auditLogService);
    }

    @Test
    void head_withValidJwt_stillNotLogged() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("HEAD", "/api/certificates");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter().doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(auditLogService);
        // HEAD bị loại trước bước đọc JWT — JwtService không được gọi tới.
        verifyNoInteractions(jwtService);
    }

    @Test
    void post_withValidJwt_stillLogs_writeBehaviorUnchanged() throws Exception {
        when(jwtService.extractUsername("good")).thenReturn("alice");
        when(jwtService.extractRole("good")).thenReturn("RECEPTION");
        when(jwtService.extractPartnerId("good")).thenReturn(9);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/students");
        request.addHeader("Authorization", "Bearer good");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(201);

        filter().doFilter(request, response, filterChain);

        verify(auditLogService).record(
                eq("alice"), eq("RECEPTION"), eq(9),
                eq("POST"), eq("/api/students"), isNull(),
                eq(201), any(), isNull());
    }
}
