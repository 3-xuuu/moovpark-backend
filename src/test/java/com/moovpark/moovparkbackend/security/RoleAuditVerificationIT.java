package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Tag;

/**
 * Lỗ hổng ROLE-AUDIT CHƯA vá. Mỗi test assert hành vi an toàn → đỏ là đúng cho tới khi vá.
 * Tag {@code known-vulnerabilities}: task {@code test} loại ra, task {@code knownVulnerabilities}
 * chạy riêng (được phép fail). Vá xong → chuyển test sang {@link RoleAuditRegressionIT}.
 *
 * <p>Trống — không còn lỗ hổng nào đang chờ vá (21/09/2026, sau Lô 2b: #7 #8 #9 đã chuyển
 * sang {@link RoleAuditRegressionIT}). Giữ lại lớp rỗng để mục tiếp theo có chỗ viết vào.</p>
 */
@Tag("known-vulnerabilities")
class RoleAuditVerificationIT extends RoleAuditTestSupport {
}
