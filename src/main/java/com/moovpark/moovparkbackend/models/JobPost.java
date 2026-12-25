package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EducationReq;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.ExperienceReq;
import com.moovpark.moovparkbackend.models.enums.JobLevel;
import com.moovpark.moovparkbackend.models.enums.WorkMode;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * JobPost — 1 tin tuyển dụng do center/complex đăng, hiển thị công khai trên
 * talent.moovpark.com khi status=PUBLISHED.
 *
 * WHY partnerId (không rootTenantId denormalize như Teacher): v1 recruitment
 * chỉ root (CENTER/COMPLEX) đăng tin, chưa mở delegation xuống zone — xem
 * project_branch_delegation. partnerId ở đây LUÔN là root.
 */
@Entity
@Table(name = "job_posts")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobPost extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /**
     * Chức danh (job_categories) — thay role_kind/role_other enum cũ. NULL chỉ
     * xảy ra với data cũ chưa migrate được (role_kind=OTHER); tin MỚI bắt buộc
     * có category (CreateJobPostRequest @NotNull). Xem V20260804_02.
     */
    @Column(name = "job_category_id")
    private Integer jobCategoryId;

    @Nationalized
    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "salary_currency", length = 10)
    private String salaryCurrency;

    /** Đơn vị của salaryMin/Max. SESSION thì form hiện trước phí Talent mỗi buổi. NULL = tin cũ. */
    @Enumerated(EnumType.STRING)
    @Column(name = "salary_unit", length = 10)
    private SalaryUnit salaryUnit;

    // ── Dữ liệu lớp gia sư (V104_1). Mã ngăn cách dấu phẩy, xem TalentTutoringCodes. ──

    /** Mã TutorSubject. NULL = tin không phải dạy môn cụ thể. */
    @Column(columnDefinition = "TEXT")
    private String subjects;

    /** Mã GradeLevel. */
    @Column(name = "grade_levels", columnDefinition = "TEXT")
    private String gradeLevels;

    /**
     * Toạ độ nơi dạy, để lọc khoảng cách và vẽ bản đồ. Tạo tin mà không chấm thì
     * lấy toạ độ trung tâm (partners.latitude/longitude).
     */
    @Column
    private Double latitude;

    @Column
    private Double longitude;

    /** Lớp dạy online: khoảng cách không còn là điều kiện. */
    @Column(name = "is_online", nullable = false)
    @Builder.Default
    private boolean online = false;

    /** Lớp có sẵn mà tin này tuyển cho (V104_3); Hired điền sẵn lớp này. Null = tin chung. */
    @Column(name = "class_id")
    private Integer classId;

    /** Khung giờ lớp học, mã {@code MON_MORNING}... */
    @Column(name = "schedule_slots", columnDefinition = "TEXT")
    private String scheduleSlots;

    @Column(nullable = false, length = 2)
    private String country;

    @Nationalized
    @Column(length = 120)
    private String province;

    /** Số vị trí cần tuyển cho tin này. NULL = không công bố số lượng. */
    @Column
    private Integer headcount;

    /**
     * Địa chỉ NƠI LÀM VIỆC thật sự — KHÁC partners.address (địa chỉ trung tâm).
     * NULL = làm việc tại địa chỉ trung tâm (đã trả kèm trong PublicJobDetail).
     */
    @Nationalized
    @Column(name = "work_address", length = 255)
    private String workAddress;

    @Column(name = "min_years_exp")
    private Integer minYearsExp;

    @Nationalized
    @Column(name = "working_hours", length = 255)
    private String workingHours;

    @Column(name = "starts_on")
    private LocalDate startsOn;

    @Nationalized
    @Column(name = "contact_name", length = 150)
    private String contactName;

    @Column(name = "contact_phone", length = 50)
    private String contactPhone;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Mỗi dòng 1 ý — parse bằng split("\n") ở DTO layer, không cần bảng con. */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String requirements;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String benefits;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private JobPostStatus status = JobPostStatus.DRAFT;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    /** Mốc xếp thứ tự "mới nhất" của tin tự nhiên: = lúc đăng, hoặc lúc "Làm mới tin" gần nhất (V217). */
    @Column(name = "bumped_at")
    private LocalDateTime bumpedAt;

    /** Lúc đã gửi thư nhắc sắp hết hạn; xoá khi gia hạn để lần hết hạn kế nhắc lại. */
    @Column(name = "expiry_reminded_at")
    private LocalDateTime expiryRemindedAt;

    @Column(name = "view_count", nullable = false)
    @Builder.Default
    private Integer viewCount = 0;

    /** "Hot / Việc làm gấp" — trung tâm tự đánh dấu, không suy luận tự động. */
    @Column(name = "is_urgent", nullable = false)
    @Builder.Default
    private boolean urgent = false;

    /** Đẩy tin (V176): còn hiệu lực khi lớn hơn bây giờ thì tin được xếp lên đầu danh sách công khai. */
    @Column(name = "featured_until")
    private LocalDateTime featuredUntil;

    // ──────────────────────── Bộ lọc kiểu JobsGo (V212) ────────────────────────

    @Enumerated(EnumType.STRING)
    @Column(name = "job_level", length = 30)
    private JobLevel jobLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_req", length = 20)
    private ExperienceReq experienceReq;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_req", length = 20)
    private EducationReq educationReq;

    /** Mã chứng chỉ yêu cầu (IELTS, TOEIC, TESOL, NVSP...). */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "certificate_codes", columnDefinition = "text[]", nullable = false)
    @Builder.Default
    private String[] certificateCodes = new String[0];

    @Enumerated(EnumType.STRING)
    @Column(name = "work_mode", nullable = false, length = 10)
    @Builder.Default
    private WorkMode workMode = WorkMode.ONSITE;

    /** "Lương thỏa thuận": tick trên form hoặc không nhập min/max. */
    @Column(name = "salary_negotiable", nullable = false)
    @Builder.Default
    private boolean salaryNegotiable = false;

    /** crm_subdivisions.code (34 tỉnh mới). {@link #province} vẫn là chữ tự do để hiển thị. */
    @Column(name = "province_code", length = 40)
    private String provinceCode;

    @Column(name = "ward_code", length = 40)
    private String wardCode;

    /** talent_fields.code (ngành / môn). */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "field_codes", columnDefinition = "text[]", nullable = false)
    @Builder.Default
    private String[] fieldCodes = new String[0];

    /** Tiêu đề + tên trung tâm + ngành đã bỏ dấu, viết thường — cột tìm từ khóa không phân biệt dấu. */
    @Column(name = "search_text", columnDefinition = "TEXT")
    private String searchText;

    // ──────────────────────── Duyệt tin (V175) ────────────────────────

    /** JSON [{"code","reason"}] do JobPostRiskFilter ghi lúc gửi duyệt / đăng tin; null = chưa quét. */
    @Column(name = "risk_flags", columnDefinition = "TEXT")
    private String riskFlags;

    /** Lý do admin từ chối — hiện cho tổ chức để sửa rồi gửi lại. */
    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    /** users.id của admin hệ thống đã duyệt / từ chối. */
    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    /** SHA-256 mô tả đã chuẩn hoá — dò tin đăng lặp nội dung. */
    @Column(name = "content_hash", length = 64)
    private String contentHash;

    // ──────────────────────── Domain Behavior ────────────────────────

    public void publish() {
        this.status = JobPostStatus.PUBLISHED;
        this.publishedAt = LocalDateTime.now();
        // Đăng lại không tự làm mới: chỉ lần đăng đầu đặt mốc, các lần sau phải trả phí "Làm mới tin".
        if (this.bumpedAt == null) this.bumpedAt = this.publishedAt;
        // Hạn mặc định tính từ lúc đăng (không phải lúc soạn nháp): D3 docs/TALENT_HOT_JOBS_REVIEW.md. Đăng lại tin đã hết hạn
        // (bị job tự đóng) cũng nhận hạn mới, không thì vừa đăng đã bị đóng tiếp.
        if (this.expiresAt == null || this.expiresAt.isBefore(this.publishedAt)) {
            this.expiresAt = this.publishedAt.toLocalDate().plusDays(DEFAULT_LIFETIME_DAYS).atTime(23, 59, 59);
            this.expiryRemindedAt = null;
        }
    }

    /** Lần làm mới gần nhất kể từ khi đăng, null nếu chưa làm mới (bumpedAt mặc định bằng ngày đăng lần đầu). */
    public LocalDateTime refreshedAt() {
        return bumpedAt != null && publishedAt != null && bumpedAt.isAfter(publishedAt) ? bumpedAt : null;
    }

    /** Hạn mặc định của tin khi để trống, ngày. */
    public static final int DEFAULT_LIFETIME_DAYS = 30;

    /** Hạn tối đa cho một lần đặt hoặc gia hạn, tính từ hôm nay, ngày. */
    public static final int MAX_LIFETIME_DAYS = 60;

    /** Đã quá hạn tại {@code now}. Tin không có hạn thì không bao giờ hết. */
    public boolean isExpiredAt(LocalDateTime now) {
        return expiresAt != null && expiresAt.isBefore(now);
    }

    /** Gửi lại sau khi sửa: xoá kết quả duyệt cũ để hàng duyệt không hiện lý do từ chối đã lỗi thời. */
    public void submitForReview() {
        this.status = JobPostStatus.PENDING_REVIEW;
        this.rejectionReason = null;
        this.reviewedAt = null;
        this.reviewedBy = null;
    }

    /** Đủ báo cáo: gỡ khỏi công khai, chờ admin xem lại (cờ REPORTED nằm trong {@link #riskFlags}). */
    public void hideForReports(String riskFlagsJson) {
        this.status = JobPostStatus.PENDING_REVIEW;
        this.riskFlags = riskFlagsJson;
        this.reviewedAt = null;
        this.reviewedBy = null;
    }

    public void approve(Integer reviewerUserId) {
        publish();
        this.rejectionReason = null;
        this.reviewedAt = LocalDateTime.now();
        this.reviewedBy = reviewerUserId;
    }

    public void reject(String reason, Integer reviewerUserId) {
        this.status = JobPostStatus.REJECTED;
        this.rejectionReason = reason;
        this.reviewedAt = LocalDateTime.now();
        this.reviewedBy = reviewerUserId;
    }

    /** Đang chiếm một suất "tin đang chạy" của hạn mức Lite: đang hiện công khai hoặc đang chờ duyệt. */
    public boolean occupiesActiveSlot() {
        return status == JobPostStatus.PUBLISHED || status == JobPostStatus.PENDING_REVIEW;
    }

    /** Đang được đẩy tin tại {@code now}. */
    public boolean isBoostedAt(LocalDateTime now) {
        return featuredUntil != null && featuredUntil.isAfter(now);
    }

    /** Đẩy tin {@code days} ngày: đang đẩy dở thì cộng nối vào hạn cũ, không thì tính từ {@code now}. */
    public void boostFor(int days, LocalDateTime now) {
        LocalDateTime from = isBoostedAt(now) ? featuredUntil : now;
        this.featuredUntil = from.plusDays(days);
    }

    /**
     * Đẩy trả phí {@code days} ngày (Đẩy top hoặc Lên trang chủ). Tin hết hạn trước khi kỳ đẩy xong thì kéo hạn tới hết kỳ, không
     * vượt {@link #MAX_LIFETIME_DAYS} ngày kể từ hôm nay: người trả tiền được trọn kỳ đã mua.
     */
    public void applyPaidBoost(int days, LocalDateTime now) {
        boostFor(days, now);
        if (expiresAt != null && expiresAt.isBefore(featuredUntil)) {
            java.time.LocalDate extendTo = featuredUntil.toLocalDate();
            java.time.LocalDate cap = now.toLocalDate().plusDays(MAX_LIFETIME_DAYS);
            expiresAt = (extendTo.isAfter(cap) ? cap : extendTo).atTime(23, 59, 59);
            expiryRemindedAt = null;
        }
    }

    public void close() {
        this.status = JobPostStatus.CLOSED;
    }

    public void incrementViewCount() {
        this.viewCount = (this.viewCount == null ? 0 : this.viewCount) + 1;
    }
}
