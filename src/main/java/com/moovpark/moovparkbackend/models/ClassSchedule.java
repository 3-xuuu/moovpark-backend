package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Index;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lịch học (ClassSchedule) — một buổi học cụ thể của một lớp tại một thời điểm.
 * WHY: Unique index (teacher_id, date, start_time, end_time) để ngăn Teacher bị đặt
 *      lịch chồng chéo — constraint này được enforce ở cả DB và service layer.
 */
@Entity
@Table(
    name = "class_schedules",
    indexes = @jakarta.persistence.Index(
        name = "IX_Schedule_Teacher_Date_Time",
        columnList = "teacher_id, date, start_time, end_time"
    )
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "teacher_id")
    private Integer teacherId;

    @Column(name = "partner_id")
    private Integer partnerId;

    private LocalDate date;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    private ScheduleStatus status;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "classSchedule", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassScheduleLesson> scheduleLessons = new ArrayList<>();
}
