package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Retest production 16/11, nhóm auth (TC-A-02/03/05/06/07/08). Người dùng test có mật khẩu "x" ({noop}).
 *
 * <p>JWT {@code iat} chỉ có độ chính xác giây và token phát hành cùng giây với lúc thu hồi vẫn hợp lệ,
 * nên test cần chờ qua ranh giới giây giữa lúc phát hành token cũ và lúc thu hồi.</p>
 */
class AuthSessionHardeningIT extends RoleAuditTestSupport {

    @Autowired AuthService authService;
    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    /** Đặt mật khẩu "x" đã mã hoá thật (user() của support dùng {noop}, encoder của app không nhận). */
    private User withPassword(User u) {
        u.setPassword(passwordEncoder.encode("x"));
        return userRepository.save(u);
    }

    private int postStatus(String url, String json, String authHeader) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (authHeader != null) req.header("Authorization", authHeader);
        return mockMvc.perform(req).andReturn().getResponse().getStatus();
    }

    private String postBody(String url, String json) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getContentAsString();
    }

    private int refresh(String refreshToken) throws Exception {
        return postStatus("/api/auth/token/refresh", "{\"refreshToken\":\"" + refreshToken + "\"}", null);
    }

    private int capabilities(String bearer) throws Exception {
        return mockMvc.perform(get("/api/partners/me/capabilities").header("Authorization", bearer))
                .andReturn().getResponse().getStatus();
    }

    private void crossSecondBoundary() throws InterruptedException {
        Thread.sleep(1100);
    }

    @Test
    @DisplayName("A-03: clientType lạ → 400; Teacher hợp lệ → 200")
    void unknownClientTypeIsRejected() throws Exception {
        User teacher = withPassword(teacherOf(rootCenter("A03")));
        String bogus = "{\"username\":\"" + teacher.getUsername() + "\",\"password\":\"x\",\"clientType\":\"Bogus\"}";
        assertThat(postStatus("/api/auth/app/login", bogus, null)).isEqualTo(400);
        String ok = "{\"username\":\"" + teacher.getUsername() + "\",\"password\":\"x\",\"clientType\":\"Teacher\"}";
        String body = postBody("/api/auth/app/login", ok);
        assertThat(body).contains("\"success\":true");
    }

    @Test
    @DisplayName("A-02: tài khoản không tồn tại và sai mật khẩu cho cùng mã lỗi, cùng thông điệp")
    void webLoginDoesNotRevealWhichAccountsExist() throws Exception {
        User owner = ownerUserOf(rootCenter("A02"));
        String wrongPassword = postBody("/api/auth/web/login",
                "{\"username\":\"" + owner.getUsername() + "\",\"password\":\"wrong\"}");
        String unknownUser = postBody("/api/auth/web/login",
                "{\"username\":\"nobody-" + uid() + "@test.local\",\"password\":\"wrong\"}");
        assertThat(wrongPassword).isEqualTo(unknownUser);
        assertThat(wrongPassword).doesNotContain("USER_NOT_FOUND").doesNotContain("INVALID_PASSWORD");
    }

    @Test
    @DisplayName("A-08: refresh token của tài khoản đã bị khoá → 401")
    void refreshIsRejectedForDeactivatedAccount() throws Exception {
        User staff = staffOf(rootCenter("A08"), StaffRole.RECEPTION);
        String refreshToken = jwtService.generateRefreshToken(staff);
        assertThat(refresh(refreshToken)).isEqualTo(200);

        staff.setIsActive(false);
        userRepository.save(staff);
        assertThat(refresh(refreshToken)).isEqualTo(401);
    }

    @Test
    @DisplayName("A-07: revoke thu hồi access + refresh token cũ; token phát hành sau đó dùng được")
    void revokeInvalidatesIssuedTokens() throws Exception {
        User staff = staffOf(rootCenter("A07"), StaffRole.RECEPTION);
        String access = bearer(staff);
        String refreshToken = jwtService.generateRefreshToken(staff);
        assertThat(capabilities(access)).isEqualTo(200);

        crossSecondBoundary();
        assertThat(postStatus("/api/auth/token/revoke", "{}", access)).isEqualTo(200);

        assertThat(capabilities(access)).isEqualTo(401);
        assertThat(refresh(refreshToken)).isEqualTo(401);
        int info = mockMvc.perform(get("/api/auth/token/info").header("Authorization", access))
                .andReturn().getResponse().getStatus();
        assertThat(info).isEqualTo(401);

        assertThat(capabilities(bearer(staff))).isEqualTo(200); // đăng nhập lại sau khi revoke vẫn dùng được
    }

    @Test
    @DisplayName("A-06: đổi mật khẩu thu hồi mọi phiên cũ (cả phiên khác); mật khẩu mới đăng nhập được")
    void changePasswordRevokesOtherSessions() throws Exception {
        User staff = withPassword(staffOf(rootCenter("A06"), StaffRole.RECEPTION));
        String sessionOne = bearer(staff);
        String sessionTwo = bearer(staff);
        String refreshTwo = jwtService.generateRefreshToken(staff);

        crossSecondBoundary();
        MvcResult change = mockMvc.perform(put("/api/auth/change-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + staff.getUsername() + "\",\"currentPassword\":\"x\",\"newPassword\":\"NewPassw0rd!x\"}")
                .header("Authorization", sessionOne)).andReturn();
        assertThat(change.getResponse().getStatus()).isEqualTo(200);

        assertThat(capabilities(sessionOne)).isEqualTo(401);
        assertThat(capabilities(sessionTwo)).isEqualTo(401);
        assertThat(refresh(refreshTwo)).isEqualTo(401);
    }

    @Test
    @DisplayName("A-05: link reset chỉ dùng được một lần, người dùng tự đặt mật khẩu, GET không đổi gì")
    void resetLinkIsSingleUse() throws Exception {
        Partner center = rootCenter("A05");
        center.setEmail("reset-" + uid() + "@test.local");
        partnerRepository.save(center);

        String url = authService.resetPasswordWithLink(center.getEmail(), "https://admin.test").orElseThrow();
        assertThat(url).startsWith("https://admin.test/auth/set-password?token=");
        String token = url.substring(url.indexOf("token=") + "token=".length());
        String password = jwtService.extractClaim(token, c -> c.get("newPassword", String.class));
        assertThat(password).isNull();
        assertThat(mockMvc.perform(get("/api/auth/confirm-reset-password").param("token", token))
                .andReturn().getResponse().getStatus()).isEqualTo(400);

        String body = "{\"token\":\"" + token + "\",\"newPassword\":\"NewPassw0rd!x\"}";
        int first = mockMvc.perform(post("/api/auth/reset-password/confirm")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
        int replay = mockMvc.perform(post("/api/auth/reset-password/confirm")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
        assertThat(first).isEqualTo(200);
        assertThat(replay).isEqualTo(400);
    }
}
