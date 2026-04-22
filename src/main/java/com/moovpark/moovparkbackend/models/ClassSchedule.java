package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.JdbcTypeCode;
import java.sql.Types;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ClassSchedule — Lịch học cụ thể cho 1 buổi.
 */
@Entity
@Table(name = "class_schedules", indexes = @Index(name = "IX_Schedule_Teacher_Date_Time", columnList = "teacher_id, date, start_time, end_time"))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassSchedule extends BaseEntity {

    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "teacher_id")
    private Integer teacherId;

    @Column(name = "partner_id")
    private Integer partnerId;

    private LocalDate date;

    @Column(name = "start_time", columnDefinition = "time")
    @JdbcTypeCode(Types.TIME)
    private LocalTime startTime;

    @Column(name = "end_time", columnDefinition = "time")
    @JdbcTypeCode(Types.TIME)
    private LocalTime endTime;

    /** Scheduled / Completed / Cancelled */
    @Enumerated(EnumType.STRING)
    private ScheduleStatus status;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @JsonIgnore
    @OneToMany(mappedBy = "classSchedule", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassScheduleLesson> scheduleLessons = new ArrayList<>();
}
