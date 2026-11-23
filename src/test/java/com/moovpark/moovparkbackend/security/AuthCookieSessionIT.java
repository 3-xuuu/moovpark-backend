package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** TC-I-01: HttpOnly cookie sessions alongside Bearer (cookie mode ON). */
@TestPropertySource(properties = {
        "app.auth.cookie.enabled=true",
        "app.auth.cookie.domain=.moovpark.com",
        "app.auth.cookie.secure=true",
        "app.auth.cookie.same-site=Lax"})
class AuthCookieSessionIT extends RoleAuditTestSupport {

    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    private User staffWithPassword() {
        User u = staffOf(rootCenter("CK"), StaffRole.RECEPTION);
        u.setPassword(passwordEncoder.encode("x"));
        return userRepository.save(u);
    }

    private MvcResult login(User u, boolean cookieMode, String url) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + u.getUsername() + "\",\"password\":\"x\"}");
        if (cookieMode) req.header("X-Auth-Mode", "cookie");
        return mockMvc.perform(req).andReturn();
    }

    private static String setCookie(MvcResult r, String name) {
        List<String> all = r.getResponse().getHeaders("Set-Cookie");
        return all.stream().filter(h -> h.startsWith(name + "=")).findFirst().orElse(null);
    }

    private static String value(String setCookie) {
        return setCookie.substring(setCookie.indexOf('=') + 1, setCookie.indexOf(';'));
    }

    @Test
    @DisplayName("login: cookies only with X-Auth-Mode: cookie; body unchanged; exact attributes")
    void cookiesIssuedOnlyWhenRequested() throws Exception {
        User u = staffWithPassword();
        MvcResult plain = login(u, false, "/api/auth/token");
        assertThat(plain.getResponse().getHeaders("Set-Cookie")).isEmpty();

        MvcResult web = login(u, true, "/api/auth/token");
        String at = setCookie(web, "mp_at");
        String rt = setCookie(web, "mp_rt");
        assertThat(at).contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/;", "Domain=.moovpark.com", "Max-Age=604800");
        assertThat(rt).contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api/auth/token/", "Domain=.moovpark.com", "Max-Age=604800");
        assertThat(body(web)).contains("access_token").contains("refresh_token");

        MvcResult webLogin = login(u, true, "/api/auth/web/login");
        assertThat(body(webLogin)).contains("\"token\"");
        assertThat(setCookie(webLogin, "mp_at")).isNotNull();
        assertThat(login(u, false, "/api/auth/web/login").getResponse().getHeaders("Set-Cookie")).isEmpty();
    }

    @Test
    @DisplayName("filter: mp_at authenticates; unsafe method needs X-Requested-With; Bearer unaffected")
    void filterAuthenticatesFromCookieWithCsrfGuard() throws Exception {
        User u = staffWithPassword();
        String at = value(setCookie(login(u, true, "/api/auth/token"), "mp_at"));
        Cookie c = new Cookie("mp_at", at);

        assertThat(mockMvc.perform(get("/api/partners/me/capabilities").cookie(c)).andReturn().getResponse().getStatus()).isEqualTo(200);

        int noMarker = mockMvc.perform(put("/api/auth/change-password").cookie(c)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus();
        assertThat(noMarker).isEqualTo(403);
        int withMarker = mockMvc.perform(put("/api/auth/change-password").cookie(c).header("X-Requested-With", "XMLHttpRequest")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus();
        assertThat(withMarker).isNotEqualTo(403).isNotEqualTo(401);

        // Bearer keeps working on an unsafe method with no marker.
        int bearerOk = mockMvc.perform(put("/api/auth/change-password").header("Authorization", bearer(u))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus();
        assertThat(bearerOk).isNotEqualTo(403).isNotEqualTo(401);
    }

    @Test
    @DisplayName("filter: GET /api/auth/token/info works from the mp_at cookie (web guard calls it on every load)")
    void tokenInfoWorksFromCookie() throws Exception {
        User u = staffWithPassword();
        String at = value(setCookie(login(u, true, "/api/auth/token"), "mp_at"));
        MvcResult r = mockMvc.perform(get("/api/auth/token/info").cookie(new Cookie("mp_at", at))).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(r)).contains("\"active\":true");
        assertThat(body(r)).contains("\"claims\"");
    }

    @Test
    @DisplayName("filter: a refresh token in mp_at is rejected as an access token")
    void refreshTokenInAccessCookieRejected() throws Exception {
        User u = staffWithPassword();
        String rt = jwtService.generateRefreshToken(u);
        int status = mockMvc.perform(get("/api/partners/me/capabilities").cookie(new Cookie("mp_at", rt)))
                .andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(401);
    }

    @Test
    @DisplayName("refresh via mp_rt rotates both cookies; needs CSRF marker; body refresh still works")
    void refreshViaCookieRotates() throws Exception {
        User u = staffWithPassword();
        String rt = value(setCookie(login(u, true, "/api/auth/token"), "mp_rt"));
        Cookie c = new Cookie("mp_rt", rt);

        assertThat(mockMvc.perform(post("/api/auth/token/refresh").cookie(c)).andReturn().getResponse().getStatus()).isEqualTo(403);

        crossSecond();
        MvcResult ok = mockMvc.perform(post("/api/auth/token/refresh").cookie(c).header("X-Requested-With", "XMLHttpRequest"))
                .andReturn();
        assertThat(ok.getResponse().getStatus()).isEqualTo(200);
        assertThat(setCookie(ok, "mp_at")).contains("Path=/;");
        assertThat(setCookie(ok, "mp_rt")).contains("Path=/api/auth/token/");
        assertThat(value(setCookie(ok, "mp_rt"))).isNotEqualTo(rt);
        // HttpOnly would be pointless if the body handed the same tokens to page JavaScript (TC-I-01).
        assertThat(body(ok)).doesNotContain("access_token").doesNotContain("refresh_token").doesNotContain("eyJ");
        assertThat(body(ok)).contains("\"claims\"").contains("\"role\"");

        MvcResult body = mockMvc.perform(post("/api/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + rt + "\"}")).andReturn();
        assertThat(body.getResponse().getStatus()).isEqualTo(200);
        assertThat(body.getResponse().getHeaders("Set-Cookie")).isEmpty();
        // Bearer/body clients keep the token body exactly as before.
        assertThat(body.getResponse().getContentAsString()).contains("access_token").contains("refresh_token");
    }

    @Test
    @DisplayName("revoke with cookies expires both cookies and invalidates the session")
    void logoutExpiresCookies() throws Exception {
        User u = staffWithPassword();
        MvcResult l = login(u, true, "/api/auth/token");
        Cookie at = new Cookie("mp_at", value(setCookie(l, "mp_at")));
        Cookie rt = new Cookie("mp_rt", value(setCookie(l, "mp_rt")));

        assertThat(mockMvc.perform(post("/api/auth/token/revoke").cookie(at, rt)).andReturn().getResponse().getStatus()).isEqualTo(403);

        crossSecond();
        MvcResult r = mockMvc.perform(post("/api/auth/token/revoke").cookie(at, rt).header("X-Requested-With", "XMLHttpRequest"))
                .andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(setCookie(r, "mp_at")).contains("Max-Age=0", "Path=/;", "Domain=.moovpark.com");
        assertThat(setCookie(r, "mp_rt")).contains("Max-Age=0", "Path=/api/auth/token/", "Domain=.moovpark.com");
        assertThat(mockMvc.perform(get("/api/partners/me/capabilities").cookie(at)).andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    private void crossSecond() throws InterruptedException {
        Thread.sleep(1100);
    }
}
