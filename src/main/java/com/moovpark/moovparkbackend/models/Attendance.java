package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttendanceSource;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendances")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Attendance extends BaseEntity {

    @Column(name = "class_schedule_id", nullable = false)
    private int classScheduleId;

    @Column(name = "student_id", nullable = false)
    private int studentId;

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    // WHY STRING thay vi ORDINAL (doi tu V20260730_01): voi ORDINAL, chen mot gia
    // tri enum vao GIUA day se lam sai lech toan bo data cu, va query SQL tay phai
    // tu map so -> ten. Doi thoi diem nay an toan vi Jackson van serialize enum
    // theo NAME nen JSON tra ve client KHONG he thay doi ("PRESENT" truoc va sau).
    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private AttendanceStatus status;

    private String note;

    @Column(name = "teacher_comment")
    private String teacherComment;

    @Column(name = "leave_request_id")
    private Integer leaveRequestId;

    // ── Cot phuc vu bao cao (V20260730_01) ──

    /**
     * Ngay dien ra buoi hoc, denormalize tu {@code class_schedules.date}.
     *
     * <p>WHY denormalize: moi bao cao deu loc theo khoang ngay. Neu phai JOIN
     * {@code class_schedules} thi khong index duoc. Va {@code createdAt} la thoi
     * diem giao vien bam nut, KHONG phai ngay buoi hoc — dung no de bao cao se
     * sai moi khi giao vien diem danh bu.</p>
     */
    @Column(name = "session_date")
    private LocalDate sessionDate;

    /** Thoi diem ban ghi duoc tao/cap nhat lan cuoi boi nguoi diem danh. */
    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;

    /**
     * Giao vien thuc hien diem danh.
     *
     * <p>WHY nullable: ban ghi do MoovPass scan sinh ra khong gan voi giao vien
     * nao (xem {@link AttendanceSource#MOOVPASS_SCAN}).</p>
     */
    @Column(name = "recorded_by_teacher_id")
    private Integer recordedByTeacherId;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private AttendanceSource source;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_schedule_id", insertable = false, updatable = false)
    private ClassSchedule classSchedule;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_request_id", insertable = false, updatable = false)
    private LeaveRequest leaveRequest;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
