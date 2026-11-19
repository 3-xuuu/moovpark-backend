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

    /**
     * Course mà buổi học này phục vụ. BẮT BUỘC ở create flow.
     * WHY tách khỏi class: 1 class có thể học nhiều course xen kẽ trong tuần
     * (vd: lớp Toán nâng cao học cả course "Số học" T2 và "Hình học" T4).
     */
    @Column(name = "course_id")
    private Integer courseId;

    private LocalDate date;

    @Column(name = "start_time", columnDefinition = "time")
    @JdbcTypeCode(Types.TIME)
    private LocalTime startTime;

    @Column(name = "end_time", columnDefinition = "time")
    @JdbcTypeCode(Types.TIME)
    private LocalTime endTime;

    /** Bản chụp phòng của lớp lúc xếp lịch (V160), dùng kiểm trùng phòng. Null = không dùng phòng. */
    @Column(name = "room", length = 80)
    private String room;

    /** Scheduled / Completed / Cancelled */
    @Enumerated(EnumType.STRING)
    private ScheduleStatus status;

    /**
     * TC-B-04: name of the center holiday this session falls on, filled only for list responses.
     * Not persisted — derived from center_holidays so moving/deleting a holiday updates it.
     */
    @jakarta.persistence.Transient
    private String holidayName;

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
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;

    @JsonIgnore
    @OneToMany(mappedBy = "classSchedule", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassScheduleLesson> scheduleLessons = new ArrayList<>();
}
