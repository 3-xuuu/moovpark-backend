package com.moovpark.moovparkbackend.utils;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;

/**
 * JPA AttributeConverter — mã hoá field String at rest bằng {@link PiiCipher}
 * (AES-256-GCM). Áp thủ công qua {@code @Convert(converter = EncryptedStringConverter.class)}
 * trên field PII thuần hiển thị (SDT, địa chỉ, CCCD) — KHÔNG áp cho email/username,
 * xem WHY chi tiết ở {@link PiiCipher}.
 *
 * <p>WHY fail-open khi {@code app.crypto.pii-key} chưa cấu hình?
 * -> Môi trường dev/local thường không set biến môi trường này. Nếu ném lỗi,
 *    MỌI thao tác tạo/sửa Parent/Teacher/User sẽ vỡ ngay ở local — chặn đứng
 *    dev không liên quan gì tới bảo mật PII. Fail-open (lưu plaintext + log
 *    warn) khớp triết lý PlanQuotaValidator: thiếu config không được làm tê
 *    liệt luồng nghiệp vụ chính.</p>
 *
 * <p>WHY decrypt có fallback trả nguyên giá trị gốc khi giải mã lỗi?
 * -> Rollout không big-bang: dữ liệu CŨ đang là plaintext trong DB. Bật
 *    converter này không tự động mã hoá lại toàn bộ bảng — chỉ RECORD MỚI
 *    hoặc record được UPDATE mới trở thành ciphertext. Đọc 1 giá trị legacy
 *    (không phải Base64/GCM hợp lệ) qua decrypt() sẽ ném exception; converter
 *    bắt lại và trả nguyên giá trị đó (coi là plaintext cũ) thay vì vỡ cả
 *    request. Hệ quả: dữ liệu cũ VẪN plaintext cho tới lần ghi tiếp theo.</p>
 */
@Converter(autoApply = false)
@Slf4j
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isBlank()) return attribute;
        PiiCipher cipher = PiiCipher.instance();
        if (cipher == null || !cipher.isConfigured()) {
            log.warn("app.crypto.pii-key chưa cấu hình — lưu PII dạng plaintext (chỉ nên xảy ra ở dev/local).");
            return attribute;
        }
        return cipher.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) return dbData;
        PiiCipher cipher = PiiCipher.instance();
        if (cipher == null || !cipher.isConfigured()) {
            return dbData;
        }
        try {
            return cipher.decrypt(dbData);
        } catch (Exception e) {
            // Dữ liệu cũ chưa được mã hoá (rollout không big-bang) — coi là plaintext.
            return dbData;
        }
    }
}
