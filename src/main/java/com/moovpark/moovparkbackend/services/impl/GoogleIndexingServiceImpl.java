package com.moovpark.moovparkbackend.services.impl;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.moovpark.moovparkbackend.services.GoogleIndexingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

/**
 * Google Indexing API — báo Google crawl ngay 1 tin tuyển dụng mới publish,
 * thay vì chờ Googlebot tự ghé theo lịch quét thông thường (có thể vài ngày).
 *
 * WHY Indexing API chứ không phải "ping sitemap" kiểu cũ: endpoint truyền thống
 * (http://www.google.com/ping?sitemap=...) đã bị Google khai tử từ 2023, gọi
 * vào chỉ nhận 404 — làm thì cũng vô nghĩa. Indexing API là cách CHÍNH THỨC
 * Google còn hỗ trợ, nhưng CHỈ cho phép 2 loại nội dung: JobPosting và
 * BroadcastEvent — đúng khớp use-case tin tuyển dụng ở đây, dùng cho loại nội
 * dung khác (vd tenant landing page) là vi phạm điều khoản.
 *
 * YÊU CẦU TRƯỚC KHI TÍNH NĂNG NÀY THẬT SỰ CHẠY (không tự có, cần vận hành cấp):
 *   1. Tạo service account trên Google Cloud Console, bật "Web Search Indexing API".
 *   2. Vào Google Search Console (talent.moovpark.com đã verify quyền sở hữu) →
 *      Settings → Users and permissions → thêm email service account làm "Owner".
 *   3. Set env GOOGLE_INDEXING_CREDENTIALS_JSON = nội dung file JSON key (cùng
 *      pattern GCS_CREDENTIALS_JSON — xem GcsConfig).
 * Thiếu bước nào ở trên → credentialsJson rỗng hoặc Google trả lỗi quyền,
 * notifyUrlUpdated() chỉ log rồi thôi — KHÔNG chặn luồng publishJobPost.
 *
 * WHY @Async: quota Indexing API rất thấp (200 request/ngày) và có thể chậm/lỗi
 * mạng — không được để việc ping trở thành điều kiện chặn publish tin thật.
 */
@Service
@Slf4j
public class GoogleIndexingServiceImpl implements GoogleIndexingService {

    private static final String INDEXING_SCOPE = "https://www.googleapis.com/auth/indexing";
    private static final String INDEXING_ENDPOINT = "https://indexing.googleapis.com/v3/urlNotifications:publish";

    @Value("${app.google-indexing.credentials-json:}")
    private String credentialsJson;

    private final RestClient restClient = RestClient.create();

    @Override
    @Async
    public void notifyUrlUpdated(String url) {
        send(url, "URL_UPDATED");
    }

    @Override
    @Async
    public void notifyUrlDeleted(String url) {
        send(url, "URL_DELETED");
    }

    private void send(String url, String type) {
        if (credentialsJson == null || credentialsJson.isBlank()) {
            log.debug("Google Indexing API chưa cấu hình (app.google-indexing.credentials-json rỗng) — bỏ qua {} cho {}", type, url);
            return;
        }
        try {
            GoogleCredentials creds = GoogleCredentials
                    .fromStream(new ByteArrayInputStream(credentialsJson.getBytes(StandardCharsets.UTF_8)))
                    .createScoped(Collections.singletonList(INDEXING_SCOPE));
            creds.refreshIfExpired();
            AccessToken token = creds.getAccessToken();

            restClient.post()
                    .uri(INDEXING_ENDPOINT)
                    .header("Authorization", "Bearer " + token.getTokenValue())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("url", url, "type", type))
                    .retrieve()
                    .toBodilessEntity();

            log.info("Google Indexing API: đã báo {} cho {}", type, url);
        } catch (Exception e) {
            log.warn("Google Indexing API {} thất bại cho {}: {}", type, url, e.getMessage());
        }
    }
}
