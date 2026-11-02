package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thẻ MoovPass (MoovPassKey).
 * 
 * WHY: Triệt tiêu Center & PartnerMoovPass — tất cả quy về Partner Aggregate Root.
 * Đồng bộ hóa computed properties.
 */
@Entity
@Table(name = "moov_pass_keys")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassKey extends BaseEntity {

    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "class_id")
    private Integer classId;

    /**
     * WHY: Liên kết key với GuestOrder gốc (nullable) để hỗ trợ resend email.
     * Member pass (student/parent) không có guestOrderId → null là hợp lệ.
     */
    @Column(name = "guest_order_id")
    private Integer guestOrderId;

    /**
     * WHY: Truy ngược pass về RegistrationRequest gốc (chỉ có nghĩa khi
     * {@link #source} = BUNDLED_REGISTRATION). Cho phép:
     *  - Khi student cancel registration → revoke tất cả pass chưa dùng.
     *  - Báo cáo: pass nào thuộc registration nào, đã quét bao nhiêu.
     * Standalone pass → null.
     */
    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    /** Trial booking that owns this single-use entry pass. */
    @Column(name = "trial_booking_id")
    private Integer trialBookingId;

    /** Tên trẻ free-text — Entry/Day Pass bán tại quầy (không có student FK). */
    @Column(name = "child_name", length = 200)
    private String childName;

    /** Tên phụ huynh free-text — Entry/Day Pass bán tại quầy. */
    @Column(name = "parent_name_snapshot", length = 200)
    private String parentNameSnapshot;

    /**
     * WHY: Nguồn phát sinh — phân tách revenue (xem {@link MoovPassSource}).
     * Mặc định STANDALONE_PURCHASE để backward-compat với data cũ (toàn bộ
     * pass trước đây đều là standalone qua màn generate).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 32)
    @Builder.Default
    private MoovPassSource source = MoovPassSource.STANDALONE_PURCHASE;

    /**
     * WHY: Snapshot giá tại thời điểm issue — KHÔNG join CenterKeyConfig
     * mỗi lần xem revenue (config có thể đã đóng version). Bundled pass = 0.
     * Nullable để phân biệt "chưa biết" (legacy) với 0 (miễn phí có chủ đích).
     */
    @Column(name = "issue_price", precision = 18, scale = 2)
    private BigDecimal issuePrice;

    /** Currency of the selected issue-price configuration; NULL is unknown legacy evidence. */
    @Column(name = "issue_currency_code", length = 3)
    private String issueCurrencyCode;

    /**
     * WHY: Thẻ bị huỷ chủ động — KHÔNG dùng để tính status "expired"
     * (expired là logic time/usage). Revoke là tác vụ admin: khi student
     * nghỉ học giữa chừng → bundled pass chưa dùng phải bị vô hiệu hoá.
     * Giữ làm timestamp (thay vì boolean) để audit "ai/khi nào revoke".
     * Lý do revoke lưu ở {@link #revokedReason}.
     */
    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_reason", length = 500)
    private String revokedReason;

    /** Đã nhắc phụ huynh nạp thêm vì còn ít buổi (V54); xoá khi số buổi vượt ngưỡng trở lại. */
    @Column(name = "low_balance_notified_at")
    private LocalDateTime lowBalanceNotifiedAt;

    @Column(name = "key_code", nullable = false, length = 255)
    private String keyCode;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Column(name = "first_scan_at")
    private LocalDateTime firstScanAt;

    @Column(name = "duration_days", nullable = false)
    @Builder.Default
    private int durationDays = 30;

    @Column(name = "pass_category", nullable = false)
    private int passCategory;

    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(name = "qr_code_data", columnDefinition = "TEXT")
    private String qrCodeData;

    @Column(name = "qr_code_image_path", length = 255)
    private String qrCodeImagePath;

    @Column(name = "total_sessions")
    @Builder.Default
    private int totalSessions = 0;

    @Column(name = "remaining_sessions")
    @Builder.Default
    private int remainingSessions = 0;

    // --- Relationships (Lazy) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @OneToMany(mappedBy = "moovPassKey", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MoovPassScanLog> scanLogs = new ArrayList<>();

    // ──────────────────── Domain Behavior ────────────────────

    /**
     * Factory method: tạo Session Pass bundled với 1 registration.
     * <p>
     * <b>WHY tách thành factory static thay vì để service tự build:</b>
     * Đảm bảo invariant của bundled pass được enforce tại tầng domain —
     * không có cách nào tạo bundled pass mà thiếu {@code registrationRequestId}
     * hoặc set sai {@code issuePrice}. Bảo vệ revenue ledger khỏi data lệch.
     *
     * @param registration registration đã CONFIRMED (caller phải đảm bảo)
     * @param keyCode      key code unique đã generate sẵn (vì collision-check
     *                     thuộc service layer, không phải domain)
     * @param qrCodeData   QR data đã generate sẵn
     * @param totalSessions số buổi của lớp — bằng số class_schedules
     */
    public static MoovPassKey bundledForRegistration(
            RegistrationRequest registration,
            String keyCode,
            String qrCodeData,
            int totalSessions
    ) {
        if (totalSessions <= 0) {
            throw new IllegalArgumentException(
                    "Bundled pass must have at least 1 session, got: " + totalSessions);
        }
        return MoovPassKey.builder()
                .partnerId(registration.getPartnerId())
                .classId(registration.getClassId())
                .studentId(registration.getStudentId())
                .parentId(registration.getParentId())
                .registrationRequestId(registration.getId())
                .source(MoovPassSource.BUNDLED_REGISTRATION)
                .issuePrice(BigDecimal.ZERO)              // miễn phí có chủ đích — đã gộp trong học phí
                .passCategory(2)                          // class pass (Day/Session category)
                .passType(3)                              // Session Pass technical type
                .durationDays(0)                          // Session pass không có time window
                .totalSessions(totalSessions)
                .remainingSessions(totalSessions)
                .keyCode(keyCode)
                .qrCodeData(qrCodeData)
                .generatedAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7))
                .build();
    }

    /**
     * Nạp thêm buổi vào thẻ (top-up). Cộng cả {@code totalSessions} +
     * {@code remainingSessions} → nếu thẻ đã xài hết (remaining=0, status
     * "expired" do usage) thì "sống lại" vì remaining > 0. Dùng lại đúng 1 QR.
     * <p>
     * <b>WHY chặn pass đã revoke:</b> revoke là terminal state do admin chủ động
     * vô hiệu hoá — nạp thêm buổi cho thẻ đã huỷ là mâu thuẫn nghiệp vụ.
     */
    public void addSessions(int additional) {
        if (additional <= 0) {
            throw new IllegalArgumentException("Additional sessions must be > 0, got: " + additional);
        }
        if (isRevoked()) {
            throw new IllegalStateException("Cannot add sessions to a cancelled pass.");
        }
        this.totalSessions += additional;
        this.remainingSessions += additional;
    }

    @Transient
    public boolean isBundled() {
        return source == MoovPassSource.BUNDLED_REGISTRATION;
    }

    @Transient
    public boolean isRevoked() {
        return revokedAt != null;
    }

    /**
     * Revoke pass — áp dụng cho cả pass đã quét.
     * <p>
     * <b>WHY không còn guard "chưa scan":</b> mỗi đơn chỉ có MỘT thẻ nhiều buổi, và học
     * viên nghỉ giữa khoá gần như chắc chắn đã quét ít nhất một lần. Guard cũ khiến việc
     * huỷ đơn không khoá được thẻ nào, học viên đã nghỉ vẫn vào lớp. Lịch sử quét nằm ở
     * {@code scanLogs} và không bị đụng — revoke chỉ chặn các lần quét SAU.
     * <p>
     * <b>WHY không xoá row?</b> Audit trail bất biến — kế toán/legal cần
     * truy được "pass này đã từng tồn tại, bị revoke vào ngày X bởi lý do Y".
     */
    public void revoke(String reason) {
        if (revokedAt != null) return; // idempotent — đã revoke rồi thì thôi
        this.revokedAt = LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7);
        this.revokedReason = reason;
    }

    /** Lý do revoke khi học viên bị rút khỏi lớp từ màn học viên — chỉ revoke mang lý do này mới được {@link #restore()}. */
    public static final String REVOKE_REASON_WITHDRAWN = "WITHDRAWN_FROM_CLASS";

    /** Lý do khoá thẻ khi học viên bảo lưu — mở lại được khi học viên quay lại lớp. */
    public static final String REVOKE_REASON_FROZEN = "ENROLLMENT_FROZEN";

    /**
     * Mở lại thẻ bị khoá vì rút lớp nhầm. Chỉ áp cho thẻ revoke với lý do
     * {@link #REVOKE_REASON_WITHDRAWN}: thẻ bị khoá vì huỷ đơn là terminal, không tự sống lại.
     *
     * @return true nếu thẻ vừa được mở lại
     */
    public boolean restore() {
        if (revokedAt == null
                || !(REVOKE_REASON_WITHDRAWN.equals(revokedReason) || REVOKE_REASON_FROZEN.equals(revokedReason))) {
            return false;
        }
        this.revokedAt = null;
        this.revokedReason = null;
        return true;
    }

    @Transient
    public LocalDateTime getExpirationAtByTime() {
        if (firstScanAt == null) return null;

        // WHY: Business rule mới —
        //  • Entry Pass (1): chỉ 1 lượt quét → không có time window sau khi quét (usage-based).
        //  • Day Pass (2): window 24h kể từ firstScanAt (durationDays mặc định 1).
        //  • Session Pass (3): không có time window — hết khi xài hết số buổi.
        return switch (passType) {
            case 2 -> firstScanAt.plusDays(durationDays > 0 ? durationDays : 1);
            default -> null;
        };
    }

    @Transient
    public boolean isTimeExpired() {
        // WHY: Sử dụng UTC+7 sync với logic check-in.
        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7);

        // 1. Shelf-life (chưa quét lần nào) — chỉ áp dụng cho Entry & Day Pass: 30 ngày.
        //    Session Pass không có shelf-life (chỉ hết khi xài hết số buổi).
        if ((passType == 1 || passType == 2) && firstScanAt == null) {
            long shelfLifeDays = 30;
            if (java.time.temporal.ChronoUnit.DAYS.between(generatedAt, now) > shelfLifeDays) {
                return true;
            }
        }

        // 2. Usage window sau firstScanAt — chỉ Day Pass có window (24h).
        LocalDateTime usageExpiry = getExpirationAtByTime();
        return usageExpiry != null && now.isAfter(usageExpiry);
    }

    @Transient
    public boolean isUsageExpired() {
        return remainingSessions <= 0;
    }

    /**
     * WHY: .NET dùng computed property phức tạp để tính status.
     * Gom lại trong 1 method duy nhất — enum-safe.
     */
    @Transient
    public String computeStatus() {
        // WHY thứ tự ưu tiên revoked > expired > used > unused:
        // Revoked là trạng thái terminal do admin chủ động — phải hiển thị trước
        // bất kỳ trạng thái nào suy ra từ thời gian/usage để staff biết đây là
        // pass đã bị vô hiệu hoá có chủ ý, không phải pass quên dùng.
        if (isRevoked()) return "revoked";
        if (isTimeExpired()) return "expired";
        if (isUsageExpired()) return "expired";
        if (scanLogs != null && !scanLogs.isEmpty()) return "used";
        return "unused";
    }

    /**
     * Tên bé để hiển thị. WHY: {@code childName} chỉ có ở pass bán lẻ tại quầy; thẻ của học viên đã đăng ký
     * gắn {@code student_id} và để trống {@code childName} — đọc mỗi cột đó thì app phụ huynh hiện "—".
     */
    @Transient
    public String displayChildName() {
        if (student != null && student.getFullName() != null && !student.getFullName().isBlank()) {
            return student.getFullName();
        }
        return childName;
    }

    /** WHY: Tên staff quét cuối cùng — dùng cho dashboard hiển thị. */
    @Transient
    public String getLastScannedStaffName() {
        if (scanLogs == null || scanLogs.isEmpty()) return null;
        return scanLogs.stream()
                .max(java.util.Comparator.comparing(MoovPassScanLog::getCreatedAt))
                .map(sl -> sl.getStaff() != null ? sl.getStaff().getFullName() : null)
                .orElse(null);
    }
}
