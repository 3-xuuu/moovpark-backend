package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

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

    @Enumerated(EnumType.ORDINAL)
    private AttendanceStatus status;

    private String note;

    @Column(name = "teacher_comment")
    private String teacherComment;

    @Column(name = "leave_request_id")
    private Integer leaveRequestId;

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
