package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Request DTO cho trung tâm gia sư đăng hộ (docs/TALENT_PLAN.md Phase 2b). */
public class TalentRosterRequests {

    private TalentRosterRequests() {}

    /** Mời một gia sư (đã có hồ sơ hoặc chưa) vào danh sách. Chỉ email + tên: không có dữ liệu nào khác của gia sư đi qua đây. */
    public record Invite(
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @Size(max = 150) String name
    ) {}

    /**
     * Trung tâm tạo hồ sơ tối thiểu hộ gia sư chưa có tài khoản. Không có SĐT, CV, toạ độ. Chỉ công khai sau khi gia sư đồng ý qua
     * link email. Nếu email đã có hồ sơ khác, các trường hồ sơ bị bỏ qua và chỉ gửi lời mời (không lộ hồ sơ đó có tồn tại hay không).
     */
    public record ManagedProfile(
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @Size(max = 150) String fullName,
            @Size(max = 20) List<@NotBlank @Size(max = 60) String> subjects,
            @Size(max = 6) List<@NotBlank @Size(max = 30) String> gradeLevels,
            @Size(max = 120) String province,
            @Size(max = 150) String headline,
            @Size(max = 2000) String bio,
            @Size(max = 21) List<@NotBlank @Size(max = 20) String> availability,
            Boolean teachOnline
    ) {}

    /** Form liên hệ gia sư đăng hộ qua trung tâm. {@code website} là honeypot, {@code botToken} là Turnstile. */
    public record ContactCentre(
            @Size(max = 160) String centreSlug,
            @NotBlank @Size(max = 100) String senderName,
            @NotBlank @Email @Size(max = 100) String senderEmail,
            @Size(max = 30) String senderPhone,
            @NotBlank @Size(min = 10, max = 1500) String message,
            @Size(max = 200) String website,
            @Size(max = 4096) String botToken
    ) {}
}
