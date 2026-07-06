package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * ClassMeetingRsvp — xác nhận "sẽ tham gia" của 1 user cho 1 {@link ClassMeeting}.
 * <p>Mô hình 1 trạng thái: có row = sẽ đi, xoá row = huỷ. UNIQUE(meeting_id,user_id)
 * đảm bảo không double. userId trỏ tới User.id (khớp với chat membership).</p>
 */
@Entity
@Table(name = "class_meeting_rsvps",
        uniqueConstraints = @UniqueConstraint(name = "uq_class_meeting_rsvp", columnNames = {"meeting_id", "user_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassMeetingRsvp extends BaseEntity {

    @Column(name = "meeting_id", nullable = false)
    private Integer meetingId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;
}
