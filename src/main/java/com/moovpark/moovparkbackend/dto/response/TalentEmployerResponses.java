package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TalentOrgType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Response DTOs cho khu nhà tuyển dụng Talent Lite (/api/talent/employer/**). */
public class TalentEmployerResponses {

    public record AuthResult(String accessToken, Integer partnerId, String orgName) {}

    /** freeActiveLimit: số tin đang chạy (PUBLISHED + PENDING_REVIEW) miễn phí; activeCount: số tin đang chiếm suất. */
    public record Quota(int freeActiveLimit, long activeCount) {}

    /**
     * Một buổi phỏng vấn phía bên tuyển. scheduledAt là giờ UTC. roomOpened = false trên buổi COMPLETED nghĩa là đã quá giờ mà
     * chưa ai mở phòng (InterviewAutoCloseJob tự đóng). candidateName null khi ứng viên đã xoá tài khoản.
     */
    public record EmployerInterview(
            Integer id, Integer applicationId, Integer jobPostId, String jobTitle, String candidateName,
            LocalDateTime scheduledAt, Integer durationMinutes, String note,
            com.moovpark.moovparkbackend.models.enums.InterviewStatus status, boolean roomOpened) {}

    /** Token để bên tuyển làm chủ phòng; cùng dạng với MoovOS (JobInterviewController). */
    public record InterviewHostToken(
            String accessToken, String hybeLiveBaseUrl, long tokenExpiresMinutes, String hostUserId, String hostDisplayName) {}

    /**
     * Kết quả nâng cấp lên MoovOS. alreadyUpgraded = true khi gọi lại (không tạo gì thêm, không gửi thư thêm). ownerEmail là
     * email đăng nhập MoovOS (cũng là email của tổ chức); adminLoginUrl là trang đăng nhập MoovOS.
     */
    public record UpgradeResult(Integer partnerId, boolean alreadyUpgraded, String ownerEmail, String adminLoginUrl) {}

    /**
     * upgraded = đã nâng cấp lên MoovOS (khi đó adminLoginUrl có giá trị). liteRules = vẫn áp luật Talent của Lite (chưa có
     * add-on TALENT_NETWORK); hạn mức tin miễn phí chỉ có nghĩa khi liteRules = true.
     */
    public record EmployerProfile(
            Integer partnerId,
            String orgName,
            TalentOrgType orgType,
            String email,
            String phone,
            String address,
            String province,
            String country,
            String taxCode,
            boolean verified,
            LocalDateTime verifiedAt,
            Quota quota,
            boolean upgraded,
            boolean liteRules,
            String adminLoginUrl
    ) {}

    // ───────────────────────────── Ví Moov Credits (slice 1e) ─────────────────────────────

    /** Credits sắp hết hạn: tổng các lô hết hạn trong 30 ngày tới và hạn gần nhất. */
    public record ExpiringSoon(BigDecimal credits, LocalDateTime expiresAt) {}

    /** Giá Lite tính bằng Credits. */
    public record WalletPrices(long extraPost, long boost7d, long unlockContact, long homeSlot7d, long bump) {}

    public record TopUpRange(long minCredits, long maxCredits) {}

    /** enabled = cờ pháp lý APP_TALENT_WALLET_ENABLED; tắt thì Lite chỉ có hạn mức miễn phí. */
    public record WalletView(boolean enabled, BigDecimal creditsBalance, ExpiringSoon expiringSoon, WalletPrices prices,
                             TopUpRange topUp) {}

    /**
     * type: TOPUP | CHARGE | REFUND | EXPIRY. reason: loại dòng sổ chi tiết (TOPUP, FEE, FEE_REVERSAL, EXTRA_POST, BOOST,
     * UNLOCK_CONTACT, EXPIRY). credits có dấu (nạp dương, trừ âm). expiresAt chỉ có ở dòng nạp.
     */
    public record WalletLedgerRow(Integer id, String type, BigDecimal credits, String reason, LocalDateTime createdAt,
                                  LocalDateTime expiresAt) {}

    public record TopUpResult(String checkoutUrl, String orderId, String provider) {}
}
