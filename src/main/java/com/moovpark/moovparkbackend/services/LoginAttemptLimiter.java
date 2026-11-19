package com.moovpark.moovparkbackend.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

/**
 * Chặn dò mật khẩu (TC-I-03/TC-A-02: 22 lần đăng nhập sai liên tiếp vẫn trả 200, không khoá, không 429).
 *
 * <p>Mỗi lượt đăng nhập tính vào hai bộ đếm cửa sổ cố định 15 phút: theo tài khoản (mặc định 10 lượt: người thật hiếm khi
 * thử quá số này) và theo IP (mặc định 120 lượt: đủ rộng cho cả một trường cùng NAT vào lớp một lúc, nhưng chặn được một
 * IP quét nhiều tài khoản). Tính cả lượt thành công cho đơn giản và vì {@link RateLimitStore} chỉ có thao tác tăng-và-đọc.
 * Cả hai bộ đếm luôn được tăng (không dừng ở bộ đầu) để số liệu của từng bộ phản ánh đúng.</p>
 *
 * <p>Đánh đổi chấp nhận: kẻ tấn công biết tên tài khoản có thể khoá tài khoản đó tối đa 15 phút. Nơi lưu bộ đếm là
 * {@link RateLimitStore}: bộ nhớ khi chạy một instance, đặt {@code app.rate-limit.store=database} khi chạy nhiều instance.</p>
 */
@Slf4j
@Component
public class LoginAttemptLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(15);
    /** Gợi ý {@code Retry-After} cho client (giây): bằng độ dài cửa sổ. */
    public static final int RETRY_AFTER_SECONDS = (int) WINDOW.toSeconds();

    private final RateLimitStore store;
    private final int maxPerUsername;
    private final int maxPerIp;

    public LoginAttemptLimiter(RateLimitStore store,
                               @Value("${app.auth.login-max-per-username:5}") int maxPerUsername,
                               @Value("${app.auth.login-max-per-ip:120}") int maxPerIp) {
        this.store = store;
        this.maxPerUsername = maxPerUsername;
        this.maxPerIp = maxPerIp;
    }

    /** @return true when this username/IP must wait before another attempt. Does not consume a hit. */
    public boolean isBlocked(String username, String clientIp) {
        boolean ipBlocked = store.peek("login|ip|" + clientIp, WINDOW) >= maxPerIp;
        boolean userBlocked = store.peek(userKey(username), WINDOW) >= maxPerUsername;
        if (ipBlocked || userBlocked) {
            log.warn("Login rate limit hit: byIp={} byUsername={}", ipBlocked, userBlocked);
        }
        return ipBlocked || userBlocked;
    }

    /** Count a failed password check (TC-C-06: lock after five wrong passwords, not after five logins). */
    public void recordFailure(String username, String clientIp) {
        store.increment("login|ip|" + clientIp, WINDOW);
        store.increment(userKey(username), WINDOW);
    }

    /** A successful login clears the username counter; the IP counter keeps its window. */
    public void reset(String username) {
        store.reset(userKey(username));
    }

    private static String userKey(String username) {
        String user = username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
        return "login|user|" + user;
    }
}
