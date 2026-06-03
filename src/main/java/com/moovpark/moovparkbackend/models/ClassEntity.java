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

    @Column(name = "teacher_id")
    private Integer teacherId;

    /**
     * Thời điểm đóng lớp (null = đang mở). Lớp đã đóng ẩn khỏi dropdown đăng ký
     * + chặn nhận HS mới. Mô hình "học theo kỳ": hết kỳ đóng lớp, mở lớp mới.
     */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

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

    /** Đóng lớp (idempotent). */
    public void close() {
        if (closedAt == null) {
            closedAt = LocalDateTime.now();
        }
    }

    /** Mở lại lớp đã đóng. */
    public void reopen() {
        closedAt = null;
    }
}
