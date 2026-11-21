package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import jakarta.validation.constraints.*;

import java.util.List;

/** Request DTO cho lớp phụ huynh đăng công khai (docs/TALENT_PLAN.md Phase 2c). */
public class TalentClassRequests {

    /**
     * Đăng lớp. Có cấu trúc: môn (mã TutorSubject hoặc OTHER:chữ), khối (GradeLevel), lịch 7×3 (MON_MORNING...), khu vực hoặc
     * online, học phí. Liên hệ (tên, SĐT, email) không bao giờ ra API công khai. {@code website} là honeypot, {@code botToken}
     * là Turnstile.
     */
    public record Submit(
            @NotBlank @Size(max = 100) String parentName,
            @NotBlank @Pattern(regexp = "^\\+?[0-9][0-9 .\\-()]{6,19}$", message = "invalid phone number") String parentPhone,
            @NotBlank @Email @Size(max = 100) String parentEmail,
            @NotBlank @Size(max = 60) String subject,
            @NotEmpty @Size(max = 6) List<@NotBlank String> gradeLevels,
            @NotEmpty @Size(max = 21) List<@NotBlank String> scheduleSlots,
            boolean online,
            @Size(max = 10) String country,
            @Size(max = 120) String province,
            @Size(max = 120) String district,
            @NotNull @Positive @Max(1_000_000_000) Integer feeAmount,
            @NotNull SalaryUnit feeUnit,
            @Pattern(regexp = "VND|USD") String feeCurrency,
            @Size(max = 600) String note,
            @AssertTrue boolean consent,
            @Size(max = 200) String website,
            @Size(max = 4096) String botToken
    ) {}

    /** Phụ huynh sửa lớp đang mở. Môn học không đổi được (người đã nhận lớp đã chọn theo môn); muốn đổi môn thì đóng và đăng lại. */
    public record Update(
            @NotEmpty @Size(max = 6) List<@NotBlank String> gradeLevels,
            @NotEmpty @Size(max = 21) List<@NotBlank String> scheduleSlots,
            boolean online,
            @Size(max = 120) String province,
            @Size(max = 120) String district,
            @NotNull @Positive @Max(1_000_000_000) Integer feeAmount,
            @NotNull SalaryUnit feeUnit,
            @Pattern(regexp = "VND|USD") String feeCurrency,
            @Size(max = 600) String note
    ) {}

    public record Reject(@NotBlank @Size(max = 2000) String reason) {}
}
