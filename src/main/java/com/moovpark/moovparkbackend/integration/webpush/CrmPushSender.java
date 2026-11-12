package com.moovpark.moovparkbackend.integration.webpush;

/** Gửi một payload Web Push tới endpoint của trình duyệt. */
public interface CrmPushSender {

    /** Khoá VAPID đã được cấu hình và hợp lệ chưa. */
    boolean configured();

    /** @return false khi endpoint đã chết (404/410) và cần xoá subscription. */
    boolean send(String endpoint, String p256dh, String auth, String jsonPayload);
}
