package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Đợt E, Bước 1 MỤC 0-A việc 2 — {@link AiServiceKeyGuard} thay 3 bản copy-paste
 * {@code verify()}/{@code verifyKey()} giống hệt nhau ở {@code AiCreditWalletController},
 * {@code AiContextController}, {@code AiIntakeController}. Hành vi CŨ (mỗi controller tự
 * làm): {@code serviceKey} rỗng/null → bỏ qua gate hoàn toàn — "cố ý cho dev/local", nhưng
 * đúng nghĩa "bỏ qua kiểm tra vì thiếu cấu hình" mà anh yêu cầu loại bỏ.
 *
 * <p>Hành vi MỚI: gate KHÔNG BAO GIỜ tự bỏ qua ở tầng request — {@code verify()} luôn đòi
 * khớp khoá, kể cả khi chưa cấu hình (khi đó không khoá nào khớp được, luôn 401). Việc
 * "cho phép dev/test chưa cấu hình" chỉ còn ở tầng KHỞI ĐỘNG ứng dụng — ứng dụng vẫn lên
 * được (không chặn), nhưng chỉ ở profile {@code dev}/{@code test}; profile khác (bao gồm
 * "không set profile nào" — đúng trạng thái thật của prod hôm nay, xem
 * docs/security/ROLE-FIX-LOG.md Đợt E MỤC 0-A) buộc phải có khoá, không thì
 * {@code @PostConstruct} ném {@link IllegalStateException}, Spring context không lên.</p>
 */
class AiServiceKeyGuardTest {

    private static MockEnvironment envWithProfiles(String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        return env;
    }

    // ─────────────────────── verify() — tầng request ───────────────────────

    @Test
    void verify_correctKey_passes() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard("right-key", envWithProfiles());
        assertDoesNotThrow(() -> guard.verify("right-key"));
    }

    @Test
    void verify_wrongKey_rejects401() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard("right-key", envWithProfiles());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.verify("wrong-key"));
        assertEquals(401, ex.getStatusCode().value());
    }

    @Test
    void verify_nullSuppliedKey_rejects401() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard("right-key", envWithProfiles());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> guard.verify(null));
        assertEquals(401, ex.getStatusCode().value());
    }

    @Test
    void verify_blankConfiguredKey_alwaysRejects_evenWithBlankSuppliedKey() {
        // Hành vi CŨ (đã bỏ): key cấu hình rỗng + key gửi lên cũng rỗng/null -> coi như
        // "không set gì cả -> cho qua". Hành vi MỚI: rỗng == rỗng KHÔNG được coi là khớp.
        AiServiceKeyGuard guard = new AiServiceKeyGuard("", envWithProfiles("dev"));
        assertThrows(ResponseStatusException.class, () -> guard.verify(null));
        assertThrows(ResponseStatusException.class, () -> guard.verify(""));
        assertThrows(ResponseStatusException.class, () -> guard.verify("anything"));
    }

    // ─────────────────────── checkStartup() — tầng khởi động ───────────────────────

    @Test
    void startup_blankKey_noRelaxedProfile_throwsIllegalState() {
        // Đúng trạng thái PROD THẬT hôm nay: không set SPRING_PROFILES_ACTIVE nào cả.
        AiServiceKeyGuard guard = new AiServiceKeyGuard("", envWithProfiles());
        assertThrows(IllegalStateException.class, guard::checkStartup);
    }

    @Test
    void startup_blankKey_devProfile_onlyWarnsDoesNotThrow() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard(null, envWithProfiles("dev"));
        assertDoesNotThrow(guard::checkStartup);
    }

    @Test
    void startup_blankKey_testProfile_onlyWarnsDoesNotThrow() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard(null, envWithProfiles("test"));
        assertDoesNotThrow(guard::checkStartup);
    }

    @Test
    void startup_keyConfigured_anyProfile_doesNotThrow() {
        AiServiceKeyGuard guard = new AiServiceKeyGuard("some-key", envWithProfiles());
        assertDoesNotThrow(guard::checkStartup);
    }

    // ─────────────────────── real Spring context wiring ───────────────────────

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AiServiceKeyGuard.class);

    @Test
    void springContext_blankKey_defaultProfile_failsToStart() {
        // Không set spring.profiles.active -> active profiles rỗng, y hệt cách prod
        // chạy container hôm nay (xem docs/security/ROLE-FIX-LOG.md).
        runner.withPropertyValues("app.ai.service-key=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void springContext_blankKey_devProfile_startsFine() {
        runner.withPropertyValues("app.ai.service-key=", "spring.profiles.active=dev")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void springContext_keyConfigured_startsFine() {
        runner.withPropertyValues("app.ai.service-key=configured-key")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
