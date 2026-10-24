package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * CheckIn — Giáo viên check-in khi đến lớp.
 */
@Entity
@Table(name = "check_ins")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CheckIn extends BaseEntity {

    @Column(name = "schedule_id")
    private Integer scheduleId;

    @Column(name = "check_in_time")
    private LocalDateTime checkInTime;

    /** Giờ check-out do máy chủ ghi (múi giờ trung tâm); {@code null} = chưa check-out. */
    @Column(name = "check_out_time")
    private LocalDateTime checkOutTime;

    @Column(name = "photo_url")
    private String photoUrl;

    /** Ảnh chụp lúc check-out (V104_5); bắt buộc từ khi có cột này, dòng cũ để trống. */
    @Column(name = "check_out_photo_url")
    private String checkOutPhotoUrl;

    @Column(name = "teacher_id")
    private Integer teacherId;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", insertable = false, updatable = false)
    private ClassSchedule schedule;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;
}
