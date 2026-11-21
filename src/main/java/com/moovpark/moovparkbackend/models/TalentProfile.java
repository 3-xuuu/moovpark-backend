package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

/**
 * TalentProfile — hồ sơ ứng viên trên talent.moovpark.com.
 *
 * WHY KHÔNG gắn User/Auth (khác applyAsTeacher cũ): ứng viên chưa cần tài
 * khoản đăng nhập để apply — TalentProfile là identity nhẹ, khoá bằng email
 * UNIQUE (mirror cách dedupe phụ huynh theo email ở Student Excel Import).
 * Login OTP thật cho ứng viên là subsystem riêng, CHƯA làm ở lần này.
 *
 * WHY convertedUserId: khi 1 ứng viên được HIRE lần đầu, ta tạo User+Teacher/
 * Staff và lưu lại userId ở đây — nếu ứng viên đó được hire tiếp ở tin khác,
 * tái dùng User cũ thay vì tạo trùng account.
 */
@Entity
@Table(name = "talent_profiles")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentProfile extends BaseEntity {

    @Version
    @Column(nullable = false)
    private long version;

    @Column(columnDefinition = "TEXT", nullable = false, unique = true)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @Nationalized
    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Nationalized
    @Column(length = 150)
    private String headline;

    @Column(name = "years_exp")
    private Integer yearsExp;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String bio;

    /** Comma-separated — đủ dùng cho hiển thị chip, không cần bảng con. */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String skills;

    @Column(name = "cv_url", length = 500)
    private String cvUrl;

    @Column(name = "video_url", length = 500)
    private String videoUrl;

    @Column(length = 2)
    private String country;

    @Nationalized
    @Column(length = 120)
    private String province;

    @Column(name = "open_to_work", nullable = false)
    @Builder.Default
    private Boolean openToWork = true;

    // ── Hồ sơ gia sư (V104_1). Mã ngăn cách dấu phẩy, xem TalentTutoringCodes. ──

    @Column(columnDefinition = "TEXT")
    private String subjects;

    @Column(name = "grade_levels", columnDefinition = "TEXT")
    private String gradeLevels;

    /**
     * Chứng chỉ khai bằng chữ ở V104_1. Từ V104_3 chứng chỉ nằm ở bảng talent_certificates (có file, có xác minh);
     * cột này chỉ còn dữ liệu cũ đã được chép sang, không ghi nữa.
     */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String certificates;

    /**
     * Tâm khu vực dạy, đã làm tròn ~1 km (TalentTutoringCodes#roundCoordinate).
     * Dữ liệu cá nhân: không trả ra API công khai, chỉ dùng tính khoảng cách.
     */
    @Column(name = "teach_latitude")
    private Double teachLatitude;

    @Column(name = "teach_longitude")
    private Double teachLongitude;

    @Column(name = "teach_radius_km")
    private Integer teachRadiusKm;

    @Column(name = "teach_online", nullable = false)
    @Builder.Default
    private boolean teachOnline = false;

    /** Khung giờ rảnh, mã {@code MON_MORNING}... */
    @Column(columnDefinition = "TEXT")
    private String availability;

    /** Admin MoovPark đã xác minh danh tính (xem giấy tờ ngoài hệ thống). Không lưu ảnh CCCD. */
    @Column(name = "identity_verified_at")
    private java.time.LocalDateTime identityVerifiedAt;

    @Column(name = "identity_verified_by_user_id")
    private Integer identityVerifiedByUserId;

    /**
     * Gia sư tự bật để hiện ở /tutors (V180). Chỉ hiện khi đồng thời {@link #openToWork}. Mặc định tắt: không ai bị đưa lên
     * danh sách công khai mà không chủ động.
     */
    @Column(name = "public_profile", nullable = false)
    @Builder.Default
    private boolean publicProfile = false;

    /** Ảnh đại diện (CDN công khai, V186). Chỉ hiện ở /tutors khi hồ sơ công khai. */
    @Column(name = "avatar_url", columnDefinition = "text")
    private String avatarUrl;

    /** Bị ẩn khỏi /tutors vì đủ báo cáo (V185); không đổi {@link #publicProfile}. Admin bỏ qua báo cáo thì xoá cột này. */
    @Column(name = "report_hidden_at")
    private java.time.LocalDateTime reportHiddenAt;

    /** Slug trong URL công khai, ngẫu nhiên, tạo lần đầu bật công khai và giữ nguyên sau đó. */
    @Column(name = "public_slug", length = 80)
    private String publicSlug;

    /**
     * Trung tâm gia sư tạo hộ hồ sơ này cho gia sư chưa có tài khoản (V182); NULL = gia sư tự tạo. Hồ sơ đăng hộ chỉ công khai
     * sau khi gia sư đồng ý ({@code talent_roster.status = CONSENTED} với đúng trung tâm này).
     */
    @Column(name = "managed_by_partner_id")
    private Integer managedByPartnerId;

    @Column(name = "converted_user_id")
    private Integer convertedUserId;

    /**
     * Hồ sơ đã đủ để nộp đơn chưa — tên, số điện thoại và CV.
     *
     * <p>Đây là mức tối thiểu để trung tâm chấm được: thiếu CV thì người tuyển
     * chỉ nhận về một cái tên và không có gì để đánh giá, thiếu số điện thoại
     * thì không gọi mời phỏng vấn được.</p>
     *
     * <p>Lưu ý fullName gần như luôn pass: lần đăng nhập đầu tiên hệ thống điền
     * tạm phần trước @ của email (xem TalentAuthServiceImpl) vì cột NOT NULL.
     * Cổng thật sự nằm ở phone + cvUrl.</p>
     */
    public boolean isComplete() {
        return hasText(fullName) && hasText(phone) && hasText(cvUrl);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }

}
