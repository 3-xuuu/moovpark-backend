package com.moovpark.moovparkbackend.assessment;

import java.time.LocalDateTime;

/**
 * Bản chụp chữ ký điện tử dựa trên tài khoản đã xác thực.
 *
 * <p>Tên, vai trò và thời điểm được chụp tại lúc ký. Không đọc lại hồ sơ người dùng khi dựng PDF,
 * nên đổi tên hoặc quyền sau này không làm thay đổi học bạ đã phát hành.</p>
 */
public record ReportSignature(
        Integer userId,
        String name,
        String role,
        String action,
        int approvalStep,
        LocalDateTime signedAt,
        String imageUrl
) {}
