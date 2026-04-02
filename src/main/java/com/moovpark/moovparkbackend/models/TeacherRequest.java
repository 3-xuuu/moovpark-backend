package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RequestType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * TeacherRequest — Gộp TeacherInvitation + TeacherApplication.
 * <p>
 * WHY: Invitation (partner mời teacher) và Application (teacher ứng tuyển) 
 * có cùng cấu trúc dữ liệu. Phân biệt qua {@link RequestType}.
 */
@Entity
@Table(name = "teacher_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherRequest extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false)
    private RequestType requestType;

    @Column(name = "teacher_id", nullable = false)
    private int teacherId;

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    /** Pending / Accepted / Rejected / Approved */
    @Column(nullable = false)
    @Builder.Default
    private String status = "Pending";

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
