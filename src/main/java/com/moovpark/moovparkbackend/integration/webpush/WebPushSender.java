package com.moovpark.moovparkbackend.integration.webpush;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Security;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Web Push chuẩn VAPID: mã hoá payload bằng AES-GCM qua thư viện {@code web-push}, gửi thẳng tới endpoint của trình duyệt.
 *
 * <p>Khoá VAPID lấy từ biến môi trường; thiếu khoá thì không dựng {@link PushService} và mọi lần gửi bị bỏ qua. Endpoint
 * 404/410 nghĩa là trình duyệt đã huỷ đăng ký: trả false để tầng service xoá hàng.</p>
 */
@Slf4j
@Component
public class WebPushSender implements CrmPushSender {

    private final String publicKey;
    private final String privateKey;
    private final String subject;
    private final int ttl;
    private volatile PushService pushService;

    public WebPushSender(@Value("${app.crm.push.public-key:}") String publicKey,
                         @Value("${app.crm.push.private-key:}") String privateKey,
                         @Value("${app.crm.push.subject:mailto:it@moovpark.com}") String subject,
                         @Value("${app.crm.push.ttl-seconds:3600}") int ttl) {
        this.publicKey = publicKey == null ? "" : publicKey.trim();
        this.privateKey = privateKey == null ? "" : privateKey.trim();
        this.subject = subject;
        this.ttl = Math.max(60, ttl);
    }

    @PostConstruct
    void init() {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        if (!hasKeys()) {
            log.info("[CRM-PUSH] thiếu khoá VAPID; thông báo trình duyệt tắt");
            return;
        }
        try {
            this.pushService = new PushService(publicKey, privateKey, subject);
        } catch (Exception ex) {
            log.warn("[CRM-PUSH] khoá VAPID không hợp lệ: {}", ex.getClass().getSimpleName());
        }
    }

    @Override
    public boolean configured() {
        return pushService != null;
    }

    private boolean hasKeys() {
        return !publicKey.isBlank() && !privateKey.isBlank();
    }

    @Override
    public boolean send(String endpoint, String p256dh, String auth, String jsonPayload) {
        PushService service = pushService;
        if (service == null) return true;
        Future<HttpResponse> future = null;
        try {
            Notification notification = Notification.builder()
                    .endpoint(endpoint)
                    .userPublicKey(p256dh)
                    .userAuth(auth)
                    .payload(jsonPayload)
                    .ttl(ttl)
                    .build();
            future = service.sendAsync(notification);
            int status = future.get(10, TimeUnit.SECONDS).getStatusLine().getStatusCode();
            if (status == 404 || status == 410) return false;
            if (status < 200 || status >= 300) {
                log.warn("[CRM-PUSH] endpoint trả HTTP {}", status);
            }
            return true;
        } catch (TimeoutException ex) {
            // Một endpoint treo không được giữ luồng thông báo chung; lần sau thử lại.
            if (future != null) future.cancel(true);
            log.warn("[CRM-PUSH] endpoint quá 10 giây, bỏ qua lần này");
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return true;
        } catch (Exception ex) {
            // Không xoá subscription vì lỗi mạng/khoá tạm; lần thông báo sau thử lại.
            log.warn("[CRM-PUSH] gửi lỗi: {}", ex.getClass().getSimpleName());
            return true;
        }
    }
}
