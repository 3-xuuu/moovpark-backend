package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * ClassMeeting — lịch họp/sự kiện của 1 lớp do GV tạo.
 * <p>Phụ huynh RSVP "sẽ tham gia" ({@link ClassMeetingRsvp}) để GV biết ai đi.
 * Không mở phòng online — chỉ điểm danh xác nhận. Card lịch cũng được nhúng vào
 * group chat lớp qua {@link Message#getMeetingId()}.</p>
 */
@Entity
@Table(name = "class_meetings")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassMeeting extends BaseEntity {

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    /** GV tạo lịch (Teacher.id). */
    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Nationalized
    @Column(name = "title", nullable = false)
    private String title;

    @Nationalized
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Nationalized
    @Column(name = "location")
    private String location;

    @Column(name = "meeting_at", nullable = false)
    private LocalDateTime meetingAt;

    /**
     * Mốc đã bắn thông báo nhắc "sắp tới giờ họp" (30' trước {@link #meetingAt}).
     * NULL = chưa nhắc. Set 1 lần bởi {@code ClassMeetingReminderJob} để chống
     * bắn trùng.
     */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;
}
