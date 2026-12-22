package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request DTOs cho khu nhà tuyển dụng Talent Lite (/api/talent/employer/**). */
public class TalentEmployerRequests {

    /** turnstileToken: token Cloudflare Turnstile, cùng hành động "talent_otp" với form đăng nhập ứng viên. */
    public record RequestOtpRequest(@NotBlank @Email String email, @Size(max = 2048) String turnstileToken) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank @Size(max = 10) String code) {}

    public record SignupRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(max = 10) String code,
            @NotBlank @Size(max = 255) String orgName,
            @NotNull TalentOrgType orgType,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 500) String address,
            @NotBlank @Size(max = 120) String province,
            /** Mã ISO 3166-1 alpha-2 (VN, SG...). */
            @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$", message = "country must be a 2-letter ISO code") String country,
            /** Tuỳ chọn. Chữ, số, gạch ngang (MST VN: 10 số hoặc 10 số-3 số). */
            @Size(max = 20) @Pattern(regexp = "^[A-Za-z0-9\\- ]*$", message = "taxCode may only contain letters, digits and '-'")
            String taxCode
    ) {}

    /** Không cho đặt HIRED ở đây — dùng POST /applications/{id}/hire (cùng luật Phase 0 B1). */
    public record MoveStageRequest(
            @NotNull com.moovpark.moovparkbackend.models.enums.ApplicationStage stage,
            @Size(max = 2000) String note
    ) {}

    /** Hẹn hoặc dời lịch phỏng vấn. scheduledAt là giờ UTC, không hậu tố; khoảng cho phép kiểm trong service. */
    public record InterviewRequest(
            @NotNull java.time.LocalDateTime scheduledAt,
            Integer durationMinutes,
            @Size(max = 1000) String note
    ) {}

    /** Mã phòng HybeLive vừa tạo. Mã đi vào link trong email nên chỉ nhận chữ, số, gạch nối. */
    public record InterviewRoomRequest(
            @NotBlank @Size(max = 64) @jakarta.validation.constraints.Pattern(regexp = "[A-Za-z0-9_-]+") String code) {}

    /**
     * Nâng cấp lên MoovOS. Không nhận mật khẩu: giống mọi tenant MoovOS mới, hệ thống tạo mật khẩu tạm và gửi qua email
     * của tổ chức (không có mật khẩu nào đi qua Talent).
     */
    public record UpgradeRequest(@NotBlank @Size(max = 120) String ownerName) {}

    /** Nạp Moov Credits. Khoảng cho phép kiểm trong service (trả mã TALENT_WALLET_AMOUNT_OUT_OF_RANGE kèm min/max). */
    public record TopUpRequest(@NotNull Integer credits) {}

    /** Gửi tin; confirmCharge = đồng ý trả Credits cho tin thứ 4 trở đi. */
    public record SubmitJobPostRequest(Boolean confirmCharge) {}
}
