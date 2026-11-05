package com.moovpark.moovparkbackend.models.enums;

/**
 * Địa chỉ email của khách là thật hay địa chỉ giữ chỗ.
 *
 * <p>Lead Ads có thể chỉ có SĐT. CRM vẫn cần một email để giữ UNIQUE/email_hash, nên dùng
 * {@code meta-<leadgen_id>@meta.invalid} và đánh dấu PLACEHOLDER. Mọi luồng gửi thư/chiến dịch/chuỗi phải bỏ qua
 * PLACEHOLDER, kể cả khi cờ đồng ý bị đặt sai từ dữ liệu cũ.</p>
 */
public enum CrmEmailKind {
    REAL,
    PLACEHOLDER
}
