package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.MakeupRightSource;
import com.moovpark.moovparkbackend.models.enums.MakeupRightStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Quyền học bù (V53, docs/VONG_DOI_HOC_VIEN_PLAN.md L2): sinh khi nghỉ có phép đúng hạn hoặc trung tâm huỷ buổi, có hạn dùng,
 * dùng bằng cách đặt vào một buổi của lớp khác. Số buổi vẫn trừ ở LỚP GỐC (sổ buổi học).
 */
@Entity
@Table(name = "makeup_rights")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MakeupRight extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "home_class_id", nullable = false)
    private Integer homeClassId;

    /** Node sở hữu lớp gốc. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private MakeupRightSource source;

    /** Buổi đã nghỉ / bị huỷ làm phát sinh quyền. */
    @Column(name = "source_schedule_id", nullable = false)
    private Integer sourceScheduleId;

    /** Ngày cuối cùng được học bù (tính cả ngày này). */
    @Column(name = "expires_on", nullable = false)
    private LocalDate expiresOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    @Builder.Default
    private MakeupRightStatus status = MakeupRightStatus.AVAILABLE;

    @Column(name = "booked_schedule_id")
    private Integer bookedScheduleId;

    @Column(name = "booked_at")
    private LocalDateTime bookedAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "expiry_reminded_at")
    private LocalDateTime expiryRemindedAt;

    public boolean isLive() {
        return status == MakeupRightStatus.AVAILABLE || status == MakeupRightStatus.BOOKED;
    }

    public void book(Integer scheduleId) {
        this.status = MakeupRightStatus.BOOKED;
        this.bookedScheduleId = scheduleId;
        this.bookedAt = LocalDateTime.now();
        this.usedAt = null;
    }

    public void releaseBooking() {
        this.status = MakeupRightStatus.AVAILABLE;
        this.bookedScheduleId = null;
        this.bookedAt = null;
        this.usedAt = null;
    }

    public void markUsed() {
        this.status = MakeupRightStatus.USED;
        this.usedAt = LocalDateTime.now();
    }

    /** Điểm danh học bù bị sửa thành không đến: quay lại trạng thái đã đặt. */
    public void markBookedAgain() {
        this.status = MakeupRightStatus.BOOKED;
        this.usedAt = null;
    }
}
