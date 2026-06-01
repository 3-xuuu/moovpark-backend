package com.moovpark.moovparkbackend.integration.proguidepass;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/**
 * HybeLiveSessionClient — gọi API HybeLive (project ProGuidePass) từ MoovPark
 * theo kiểu server-to-server.
 *
 * <p><b>WHY backend gọi (không phải FE):</b> để mint token MoovPark phải giữ
 * SigningKey của ProGuidePass — secret này CHỈ được nằm ở server. FE chỉ cầm
 * token MoovPark; muốn tạo phòng thì nhờ BE làm trung gian (token exchange).</p>
 *
 * <p>Token gọi sang do {@link ProGuidePassTokenFactory} mint với
 * {@code sub = "moovpark:<userId>"} — xem {@code HybeLiveController}.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HybeLiveSessionClient {

    private final RestTemplate restTemplate;
    private final ProGuidePassTokenFactory tokenFactory;

    @Value("${integration.proguidepass.base-url}")
    private String baseUrl;

    /**
     * Tạo phòng live trên HybeLive ({@code POST /api/sessions}).
     *
     * @param sub             định danh host (vd "moovpark:4") — vào claim sub.
     * @param name            display name của host (claim name).
     * @param email           email host (claim email).
     * @param sessionName     tên phòng hiển thị.
     * @param hostDisplayName tên host hiển thị trong phòng.
     */
    public HybeLiveSession createSession(String sub, String name, String email,
                                         String sessionName, String hostDisplayName) {
        String token = tokenFactory.mintToken(sub, name, name, email);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);

        // HashMap (không Map.of) vì hostDisplayName có thể null → Map.of ném NPE.
        Map<String, Object> body = new HashMap<>();
        body.put("name", sessionName);
        body.put("hostDisplayName", hostDisplayName);

        try {
            ResponseEntity<HybeLiveSession> res = restTemplate.postForEntity(
                    baseUrl + "/api/sessions", new HttpEntity<>(body, headers), HybeLiveSession.class);
            HybeLiveSession session = res.getBody();
            if (session == null || session.code() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "HybeLive trả response rỗng khi tạo phòng.");
            }
            return session;
        } catch (RestClientException ex) {
            // Lỗi mạng / 4xx-5xx từ HybeLive → KHÔNG ném stack trace ra client MoovPark.
            log.error("HybeLive createSession thất bại (sub={}): {}", sub, ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Không tạo được phòng live HybeLive. Thử lại sau.");
        }
    }

    /** Base URL của HybeLive — FE cần để build URL QR / gọi hub / LiveKit. */
    public String getBaseUrl() {
        return baseUrl;
    }

    /** Subset response của HybeLive {@code POST /api/sessions} mà MoovPark cần. */
    public record HybeLiveSession(
            Long sessionId,
            String code,
            String name,
            String qrUrl,
            String deepLink
    ) {}
}
