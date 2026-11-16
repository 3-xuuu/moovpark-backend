package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ClassEntity — Lớp học thuộc Partner.
 */
@Entity
@Table(name = "classes")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntity extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Nationalized
    @Column(name = "class_name")
    private String className;

    @Nationalized
    private String note;
    private Integer capacity;

    /**
     * Số buổi của lớp (gói khoá học). Nguồn CHÍNH để cấp MoovPass bundled lúc
     * confirm đăng ký — không phụ thuộc đã tạo class_schedules hay chưa.
     * Nullable: lớp cũ chưa set → fallback đếm schedule (xem
     * {@code MoovPassKeyServiceImpl.resolveBundledSessionCount}).
     */
    @Column(name = "number_of_sessions")
    private Integer numberOfSessions;

    /** Phòng học mặc định của lớp (V160); buổi mới xếp lịch lấy bản chụp phòng này. Null = chưa chỉ định phòng. */
    @Column(name = "room", length = 80)
    private String room;

    @Column(name = "teacher_id")
    private Integer teacherId;

    /**
     * Thời điểm đóng lớp (null = đang mở). Lớp đã đóng ẩn khỏi dropdown đăng ký
     * + chặn nhận HS mới. Mô hình "học theo kỳ": hết kỳ đóng lớp, mở lớp mới.
     */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "cancellation_started_at")
    private LocalDateTime cancellationStartedAt;
    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;
    @Column(name = "cancellation_actor_user_id")
    private Integer cancellationActorUserId;

    /**
     * Khoá học mà lớp này dạy. Nullable: lớp cũ / trung tâm chưa khai. Trước đây khoá chỉ gắn theo TỪNG BUỔI
     * ({@code class_schedules.course_id}) nên "khung đánh giá của khoá", "kỳ trước cùng chương trình" phải đoán từ
     * lịch. Khoá phải cùng cây tenant với lớp (kiểm ở {@code ClassServiceImpl}).
     */
    @Column(name = "course_id")
    private Integer courseId;

    /** Khai giảng. Nullable: lớp liên tục không có, lớp cũ chưa khai. */
    @Column(name = "start_date")
    private java.time.LocalDate startDate;

    /** Bế giảng dự kiến. Nullable. Lớp theo khoá dùng để biết lúc nào "sắp kết thúc". */
    @Column(name = "end_date")
    private java.time.LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "class_mode", nullable = false, length = 10)
    @Builder.Default
    private com.moovpark.moovparkbackend.models.enums.ClassMode classMode =
            com.moovpark.moovparkbackend.models.enums.ClassMode.COHORT;

    /** Lớp cho phép học thử (V58): mới nhận được lượt học thử vào các buổi của lớp. */
    @Column(name = "allow_trial", nullable = false)
    @Builder.Default
    private boolean allowTrial = false;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @OneToMany(mappedBy = "classEntity", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();

    @OneToMany(mappedBy = "classEntity", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ParentClass> parentClasses = new ArrayList<>();

    // ──────────────────── Domain Behavior ────────────────────

    /** WHY: Capacity check là business rule — thuộc về entity, không phải service. */
    public boolean hasCapacity(int currentStudentCount) {
        return capacity == null || currentStudentCount < capacity;
    }

    public int activeStudentCount() {
        return (int) studentClasses.stream().filter(sc -> !sc.isWithdrawn()).count();
    }

    @Transient
    public boolean isClosed() {
        return closedAt != null;
    }

    @Transient
    public boolean isCancellationPending() {
        return cancellationStartedAt != null && closedAt == null;
    }

    @Transient
    public boolean isAcceptingEnrollments() {
        return closedAt == null && cancellationStartedAt == null;
    }

    /** Starting cancellation stops admissions; closing waits until obligations have been handled. */
    public void beginCancellation(String reason, Integer actorUserId) {
        if (cancellationStartedAt == null) {
            cancellationStartedAt = LocalDateTime.now();
            cancellationReason = reason;
            cancellationActorUserId = actorUserId;
        }
    }

    /** Đóng lớp (idempotent). */
    public void close() {
        if (closedAt == null) {
            closedAt = LocalDateTime.now();
        }
    }

    /** Mở lại lớp đã đóng. */
    public void reopen() {
        if (cancellationStartedAt != null) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_CANCELLATION_STARTED",
                    "A class being cancelled or already cancelled cannot be reopened.");
        }
        closedAt = null;
    }
}
