package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** TC-I-01 default (cookie mode OFF): the header and cookies change nothing. */
class AuthCookieDisabledIT extends RoleAuditTestSupport {

    @Autowired org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("disabled: no Set-Cookie even with X-Auth-Mode; mp_at is ignored")
    void noCookiesWhenDisabled() throws Exception {
        User u = staffOf(rootCenter("CKOFF"), StaffRole.RECEPTION);
        u.setPassword(passwordEncoder.encode("x"));
        userRepository.save(u);
        var res = mockMvc.perform(post("/api/auth/token").header("X-Auth-Mode", "cookie")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + u.getUsername() + "\",\"password\":\"x\"}")).andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        assertThat(res.getHeaders("Set-Cookie")).isEmpty();

        String at = bearer(u).substring(7);
        int status = mockMvc.perform(get("/api/partners/me/capabilities").cookie(new Cookie("mp_at", at)))
                .andReturn().getResponse().getStatus();
        assertThat(status).isIn(401, 403);
    }
}
