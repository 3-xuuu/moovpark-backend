package com.moovpark.moovparkbackend.services.talent;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.Storage;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Link tải CV / chứng chỉ của ứng viên cho nhà tuyển dụng và admin (docs/TALENT_PLAN.md B10): link có chữ ký và hết hạn sau
 * {@value #TTL_SECONDS} giây, nên link bị chuyển tiếp hoặc lưu lại sẽ chết. Quyền xem vẫn do nơi tạo link quyết định (chỉ người
 * đã thấy hồ sơ ứng tuyển mới nhận được link). File được đọc qua backend nên cũng dùng được khi object không còn công khai.
 *
 * <p>Chỉ ký {@code talent-cv/}, {@code talent-certificates/} và {@code job-applications/} (CV nộp kèm đơn trước 12/2026, nay
 * lưu vào {@code talent-cv/}) với tên file UUID; đường dẫn khác (kể cả cố ý
 * chèn {@code ../}) bị từ chối. URL không thuộc CDN của mình (dữ liệu cũ hoặc ngoài) giữ nguyên. Chưa có khoá ký thì KHÔNG
 * trả link (trả null), không rơi về URL công khai.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentFileLinks {

    public static final long TTL_SECONDS = 15 * 60;
    private static final String PURPOSE = "talent-file";
    private static final Pattern OBJECT = Pattern.compile("^(talent-cv|talent-certificates|job-applications)/[0-9a-fA-F-]{36}\\.[a-zA-Z0-9]{1,8}$");

    private final TalentAlertTokens signer;
    private final Storage storage;

    @Value("${app.gcs.bucket-name}")
    private String bucket;

    @Value("${app.gcs.public-base-url}")
    private String publicBaseUrl;

    @Value("${app.backend.url:https://api.moovpark.com}")
    private String backendUrl;

    /** Link có chữ ký cho URL đã lưu; null/rỗng → null; URL không thuộc kho talent của mình → giữ nguyên. */
    public String link(String stored) {
        if (stored == null || stored.isBlank()) return null;
        String prefix = publicBaseUrl + "/";
        if (!stored.startsWith(prefix)) return stored;
        String object = stored.substring(prefix.length());
        if (!OBJECT.matcher(object).matches()) return stored;
        long exp = Instant.now().getEpochSecond() + TTL_SECONDS;
        try {
            String sig = signer.signature(PURPOSE, object + "|" + exp);
            return backendUrl + "/api/public/talent/files?o=" + URLEncoder.encode(object, StandardCharsets.UTF_8) + "&e=" + exp + "&s=" + sig;
        } catch (IllegalStateException noKey) {
            log.warn("Talent file link not issued: signing key is not configured.");
            return null;
        }
    }

    public record Content(byte[] bytes, String contentType, String fileName) {}

    /** Đọc file sau khi kiểm chữ ký và hạn; sai chữ ký hoặc hết hạn là 403, không có file là 404. */
    public Content open(String object, long exp, String sig) {
        if (object == null || !OBJECT.matcher(object).matches()
                || !signer.signatureMatches(PURPOSE, object + "|" + exp, sig)
                || exp < Instant.now().getEpochSecond()) {
            throw new ForbiddenException("This file link is invalid or has expired.");
        }
        Blob blob = storage.get(BlobId.of(bucket, object));
        if (blob == null) throw new ResourceNotFoundException("File not found.");
        return new Content(blob.getContent(), blob.getContentType(), object.substring(object.indexOf('/') + 1));
    }
}
