package com.moovpark.moovparkbackend.security;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Set;

/**
 * Cổng service-key dùng chung cho mọi controller server-to-server dưới {@code /api/public/**}
 * gọi từ moovpark-ai-service ({@code AiCreditWalletController}, {@code AiContextController},
 * {@code AiIntakeController}) — thay 3 bản copy-paste {@code verify()}/{@code verifyKey()}
 * giống hệt nhau, cùng chung 1 lỗi: {@code serviceKey} rỗng/null thì BỎ QUA gate hoàn toàn
 * ("cố ý cho dev/local" — nhưng đúng nghĩa fail-open theo cấu hình thiếu, phát hiện khi audit
 * {@code /api/public/ai/credit-wallet/**} trên prod, xem docs/security/ROLE-FIX-LOG.md Đợt E
 * MỤC 0-A).
 *
 * <p><b>Fail-closed ở tầng REQUEST — luôn luôn:</b> {@link #verify(String)} không còn nhánh
 * "chưa cấu hình thì cho qua". Chưa cấu hình = không khoá nào khớp được = luôn 401.</p>
 *
 * <p><b>Fail-fast ở tầng KHỞI ĐỘNG — chỉ ngoài profile dev/test:</b> việc "cho phép chạy khi
 * chưa có khoá" chuyển hẳn xuống đây, không còn ở tầng request. Repo này KHÔNG có profile
 * {@code prod} nào được kích hoạt thật (docker-compose/deploy.yml không set
 * {@code SPRING_PROFILES_ACTIVE}) — prod chạy ở profile MẶC ĐỊNH (rỗng), giống hệt dev chạy
 * jar không cờ gì. Vì vậy quy tắc là default-deny: KHÔNG nằm trong danh sách nới lỏng
 * ({@code dev}, {@code test}) → bắt buộc có khoá, thiếu thì {@link IllegalStateException} chặn
 * Spring context lên — đúng trạng thái thật của prod hôm nay. Muốn chạy local không cần khoá
 * thì phải chủ động {@code -Dspring.profiles.active=dev} (hoặc {@code test}, đã dùng sẵn cho
 * test suite).</p>
 */
@Slf4j
@Component
public class AiServiceKeyGuard {

    private static final Set<String> RELAXED_PROFILES = Set.of("dev", "test");

    private final String serviceKey;
    private final Environment environment;

    public AiServiceKeyGuard(@Value("${app.ai.service-key:}") String serviceKey, Environment environment) {
        this.serviceKey = serviceKey;
        this.environment = environment;
    }

    @PostConstruct
    void checkStartup() {
        if (isConfigured()) {
            return;
        }
        String[] activeProfiles = environment.getActiveProfiles();
        if (isRelaxedProfile(activeProfiles)) {
            log.warn("app.ai.service-key CHUA duoc cau hinh (active profiles={}). Cac endpoint dung "
                            + "AiServiceKeyGuard se TU CHOI moi request (fail-closed, 401) cho toi khi "
                            + "APP_AI_SERVICE_KEY duoc set.",
                    Arrays.toString(activeProfiles));
            return;
        }
        throw new IllegalStateException(
                "app.ai.service-key la BAT BUOC ngoai profile dev/test (active profiles=" +
                        Arrays.toString(activeProfiles) + "). Dat bien moi truong APP_AI_SERVICE_KEY, hoac " +
                        "kich hoat profile 'dev'/'test' neu day chu dinh la moi truong phat trien/test.");
    }

    /**
     * So khoá bằng {@link MessageDigest#isEqual} (constant-time — tránh timing side-channel
     * cho phép dò từng byte của khoá qua độ trễ phản hồi). Chưa cấu hình ({@code serviceKey}
     * rỗng/null) luôn bị coi là KHÔNG khớp — không có nhánh bỏ qua.
     */
    public void verify(String suppliedKey) {
        byte[] expected = orEmpty(serviceKey).getBytes(StandardCharsets.UTF_8);
        byte[] actual = orEmpty(suppliedKey).getBytes(StandardCharsets.UTF_8);
        if (!isConfigured() || !MessageDigest.isEqual(expected, actual)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid AI service key");
        }
    }

    private boolean isConfigured() {
        return serviceKey != null && !serviceKey.isBlank();
    }

    private static boolean isRelaxedProfile(String[] activeProfiles) {
        for (String profile : activeProfiles) {
            if (RELAXED_PROFILES.contains(profile)) {
                return true;
            }
        }
        return false;
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }
}
