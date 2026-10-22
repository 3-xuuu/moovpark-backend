package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * StudentClass — ghi danh của một học viên trong một lớp (bảng trung gian M:N Student ↔ Class).
 *
 * <p>Khoá chính là (student, class): mỗi cặp một dòng. Rút rồi vào lại thì MỞ LẠI dòng đó; lịch sử từng lần nằm ở
 * {@link EnrollmentEvent}. {@link #status} là nguồn sự thật, ghi qua {@code EnrollmentService}; cột
 * {@code is_withdrawn} trong DB là cột TÍNH từ status (V45) để hơn 40 truy vấn đọc cũ chạy nguyên.</p>
 */
@Entity
@Table(name = "student_classes")
@IdClass(StudentClass.StudentClassId.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentClass {

    @Id
    @Column(name = "student_id")
    private int studentId;

    @Id
    @Column(name = "class_id")
    private int classId;

    @Column(name = "registration_date")
    private LocalDateTime registrationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private EnrollmentStatus status = EnrollmentStatus.ACTIVE;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "status_changed_at")
    private LocalDateTime statusChangedAt;

    /** Hạn bảo lưu; null = không hạn hoặc không đang bảo lưu. */
    @Column(name = "frozen_until")
    private LocalDate frozenUntil;

    @Column(name = "status_reason", length = 500)
    private String statusReason;

    /**
     * Kết quả hoàn thành khoá (V63); null = chưa chốt. Cố ý KHÔNG đổi {@link #status}: học viên vẫn ACTIVE trong lớp để
     * phiếu cuối kỳ, chứng chỉ và điểm danh còn đọc được.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "completion_result", length = 16)
    private com.moovpark.moovparkbackend.models.enums.CompletionResult completionResult;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Số liệu lúc chốt: chuyên cần, ngưỡng, có được học vụ ghi đè không. */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "completion_detail", columnDefinition = "jsonb")
    private com.fasterxml.jackson.databind.JsonNode completionDetail;

    /** Đơn đăng ký đã đưa học viên vào lớp (nullable: nhập Excel, chuyển dữ liệu, dòng cũ). */
    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    @Column(name="enrollment_transfer_id")
    private Integer enrollmentTransferId;

    /** Terms inherited on transfer without reusing/cancelling the old registration. */
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name="transfer_policy_snapshot", columnDefinition="jsonb")
    private com.fasterxml.jackson.databind.JsonNode transferPolicySnapshot;

    @Column(name="transfer_terms_version")
    private String transferTermsVersion;

    /**
     * Cột tính từ {@link #status} (V45) — CHỈ ĐỌC: JPQL / native SQL cũ vẫn lọc theo {@code isWithdrawn}. Ghi bằng
     * {@link #withdraw} / {@link #reactivate}, không có setter.
     */
    @Setter(AccessLevel.NONE)
    @Column(name = "is_withdrawn", insertable = false, updatable = false)
    private boolean isWithdrawn;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    // --- Domain behavior ---

    /**
     * Tính từ status, không đọc field: field chỉ có giá trị sau khi DB tính lại, còn đối tượng vừa đổi trạng thái
     * trong cùng transaction phải trả lời đúng ngay.
     */
    public boolean isWithdrawn() {
        // Khớp cột tính is_withdrawn (V51): mọi trạng thái khác ACTIVE đều không còn ở trong lớp.
        return status != EnrollmentStatus.ACTIVE;
    }

    public boolean isFrozen() {
        return status == EnrollmentStatus.FROZEN;
    }

    /** Bảo lưu tới {@code until} (null = không hạn). */
    public void freeze(java.time.LocalDate until, String reason) {
        this.status = EnrollmentStatus.FROZEN;
        this.frozenUntil = until;
        this.statusChangedAt = LocalDateTime.now();
        this.statusReason = reason;
    }

    public void withdraw(String reason) {
        this.status = EnrollmentStatus.WITHDRAWN;
        this.endDate = LocalDate.now();
        this.statusChangedAt = LocalDateTime.now();
        this.statusReason = reason;
    }

    /** Mở lại dòng đã rút (vào lại lớp, hoặc hoàn tác rút nhầm). */
    public void reactivate(Integer registrationRequestId) {
        this.status = EnrollmentStatus.ACTIVE;
        this.startDate = LocalDate.now();
        this.endDate = null;
        this.registrationDate = LocalDateTime.now();
        this.statusChangedAt = LocalDateTime.now();
        this.statusReason = null;
        this.frozenUntil = null;
        if (registrationRequestId != null) {
            this.registrationRequestId = registrationRequestId;
            this.enrollmentTransferId=null;
            this.transferPolicySnapshot=null;
            this.transferTermsVersion=null;
        }
    }

    @PrePersist
    void onCreate() {
        if (startDate == null) {
            startDate = registrationDate != null ? registrationDate.toLocalDate() : LocalDate.now();
        }
        if (statusChangedAt == null) {
            statusChangedAt = registrationDate != null ? registrationDate : LocalDateTime.now();
        }
    }

    // --- Composite Key class ---

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StudentClassId implements Serializable {
        private int studentId;
        private int classId;
    }
}
