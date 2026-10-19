package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Một lần bé được đón về (audit A9-01). Append-only; tên người đón được chụp lại lúc đón. */
@Entity
@Table(name = "student_pickups")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class StudentPickup extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "class_schedule_id")
    private Integer classScheduleId;

    /** Null khi người đón ngoài danh sách, hoặc người đó đã bị xoá khỏi danh sách (FK SET NULL). */
    @Column(name = "person_id")
    private Integer personId;

    @Column(name = "picked_up_by_name", nullable = false, length = 160)
    private String pickedUpByName;

    @Column(length = 40)
    private String relationship;

    /** Người đón có trong danh sách người được đón tại thời điểm đón. */
    @Column(nullable = false)
    private boolean listed;

    @Column(length = 500)
    private String note;

    @Column(name = "recorded_by_user_id")
    private Integer recordedByUserId;

    @Column(name = "picked_up_at", nullable = false)
    private LocalDateTime pickedUpAt;
}
