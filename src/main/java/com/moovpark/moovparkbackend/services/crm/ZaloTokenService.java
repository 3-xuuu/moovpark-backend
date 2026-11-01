package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.zalo.ZaloGatewayException;
import com.moovpark.moovparkbackend.integration.zalo.ZaloOAuthClient;
import com.moovpark.moovparkbackend.models.ZaloToken;
import com.moovpark.moovparkbackend.repositories.ZaloTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Giữ token OA và tự làm mới trước khi hết hạn.
 *
 * <p>Làm mới trong một transaction có khoá dòng ({@link ZaloTokenRepository#findForRefresh}) và lưu token mới NGAY trong
 * transaction đó: refresh token của Zalo xoay vòng, nên nếu gọi Zalo xong mà không lưu được thì token cũ đã mất hiệu lực và OA
 * phải cấp lại tay. Gọi HTTP bên trong transaction là cố ý (khác outbox): đây là thao tác hiếm (mỗi giờ một lần) và khoá dòng
 * là thứ chặn hai node làm mới cùng lúc.</p>
 */
@Service
@RequiredArgsConstructor
public class ZaloTokenService {

    /** Làm mới khi còn dưới 5 phút: đủ để một lần gửi đang chạy không dính token hết hạn giữa chừng. */
    static final Duration REFRESH_BEFORE = Duration.ofMinutes(5);

    public record Status(boolean connected, LocalDateTime accessExpiresAt, LocalDateTime refreshExpiresAt, LocalDateTime updatedAt) {
    }

    private final ZaloTokenRepository repository;
    // ObjectProvider: bản HTTP chỉ tồn tại khi app.crm.zalo.provider=zalo; chế độ log không cần (và không có) client OAuth.
    private final ObjectProvider<ZaloOAuthClient> oauthClient;

    @org.springframework.beans.factory.annotation.Value("${app.crm.zalo.refresh-valid-days:90}")
    private long refreshValidDays;

    /** Zalo báo token hỏng: coi access token là hết hạn để lần gọi sau làm mới ngay. */
    @Transactional
    public void markStale() {
        repository.findForRefresh().ifPresent(t -> {
            t.setAccessExpiresAt(LocalDateTime.now().minusSeconds(1));
            repository.saveAndFlush(t);
        });
    }

    /** Lưu cặp token ban đầu (admin dán từ Zalo) hoặc thay cặp token. */
    @Transactional
    public Status store(String accessToken, String refreshToken, long expiresInSeconds, Integer actorUserId) {
        ZaloToken token = repository.findForRefresh().orElseGet(ZaloToken::new);
        token.setId(ZaloToken.SINGLE_ID);
        token.setAccessToken(accessToken.trim());
        token.setRefreshToken(refreshToken.trim());
        token.setAccessExpiresAt(LocalDateTime.now().plusSeconds(expiresInSeconds));
        // Cặp token mới thì hạn refresh cũng tính lại (không giữ ngày cũ, nếu không thẻ trạng thái báo sai hạn).
        token.setRefreshExpiresAt(LocalDateTime.now().plusDays(refreshValidDays));
        token.setUpdatedAt(LocalDateTime.now());
        token.setUpdatedBy(actorUserId);
        return status(repository.saveAndFlush(token));
    }

    /** Access token còn dùng được; làm mới nếu sắp hết hạn. Ném {@link ZaloGatewayException} nếu chưa có token hoặc không làm mới được. */
    @Transactional
    public String accessToken() {
        ZaloToken token = repository.findForRefresh()
                .orElseThrow(() -> new ZaloGatewayException("Chưa kết nối Zalo OA (chưa có token)", false));
        if (token.getAccessExpiresAt().isAfter(LocalDateTime.now().plus(REFRESH_BEFORE))) {
            return token.getAccessToken();
        }
        ZaloOAuthClient client = oauthClient.getIfAvailable();
        if (client == null) {
            throw new ZaloGatewayException("Token Zalo sắp hết hạn nhưng chưa bật app.crm.zalo.provider=zalo để làm mới", false);
        }
        ZaloOAuthClient.Tokens fresh = client.refresh(token.getRefreshToken());
        token.setAccessToken(fresh.accessToken());
        token.setRefreshToken(fresh.refreshToken());
        token.setAccessExpiresAt(toLocal(fresh.accessExpiresAt()));
        token.setRefreshExpiresAt(fresh.refreshExpiresAt() == null ? null : toLocal(fresh.refreshExpiresAt()));
        token.setUpdatedAt(LocalDateTime.now());
        repository.saveAndFlush(token);
        return token.getAccessToken();
    }

    @Transactional(readOnly = true)
    public Status status() {
        return repository.findById(ZaloToken.SINGLE_ID).map(this::status).orElse(new Status(false, null, null, null));
    }

    private Status status(ZaloToken t) {
        return new Status(true, t.getAccessExpiresAt(), t.getRefreshExpiresAt(), t.getUpdatedAt());
    }

    private static LocalDateTime toLocal(Instant at) {
        return LocalDateTime.ofInstant(at, ZoneId.systemDefault());
    }
}
