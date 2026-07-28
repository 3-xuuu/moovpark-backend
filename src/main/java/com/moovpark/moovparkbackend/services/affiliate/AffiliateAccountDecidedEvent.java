package com.moovpark.moovparkbackend.services.affiliate;

/**
 * SYSTEM_ADMIN đã quyết định hồ sơ KOL tự đăng ký: duyệt hoặc từ chối.
 *
 * WHY mang rawPassword trong event thay vì để listener tự sinh?
 * -> Mật khẩu chỉ tồn tại dạng thô đúng 1 lần tại thời điểm duyệt (DB chỉ lưu
 *    BCrypt hash). Listener gửi mail cần chính chuỗi đó — không thể đọc ngược
 *    từ hash. NULL khi từ chối (không có gì để gửi).
 */
public record AffiliateAccountDecidedEvent(
        Long accountId,
        boolean approved,
        String rawPassword
) {}
