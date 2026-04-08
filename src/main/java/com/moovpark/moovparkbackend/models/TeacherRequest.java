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

    // WHY: .NET dùng magic strings — Java dùng constants cho type-safe.
    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_ACCEPTED = "Accepted";
    public static final String STATUS_REJECTED = "Rejected";
    public static final String STATUS_APPROVED = "Approved";

    @Column(nullable = false)
    @Builder.Default
    private String status = STATUS_PENDING;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    // ──────────────────── Domain Behavior ────────────────────

    /** WHY: Partner approves application → assign teacher. State guard tại entity. */
    public void approve() {
        guardNotTerminal("approve");
        this.status = STATUS_APPROVED;
        this.respondedAt = LocalDateTime.now();
    }

    public void reject() {
        guardNotTerminal("reject");
        this.status = STATUS_REJECTED;
        this.respondedAt = LocalDateTime.now();
    }

    /** Teacher accepts invitation from partner. */
    public void accept() {
        guardNotTerminal("accept");
        this.status = STATUS_ACCEPTED;
        this.respondedAt = LocalDateTime.now();
    }

    public boolean isPending() { return STATUS_PENDING.equals(this.status); }
    public boolean isApproved() { return STATUS_APPROVED.equals(this.status); }
    public boolean isAccepted() { return STATUS_ACCEPTED.equals(this.status); }

    private void guardNotTerminal(String action) {
        if (STATUS_APPROVED.equals(status) || STATUS_ACCEPTED.equals(status)) {
            throw new IllegalStateException(
                    "Cannot %s a request that is already %s.".formatted(action, status));
        }
        if (STATUS_REJECTED.equals(status) && !"approve".equals(action)) {
            throw new IllegalStateException(
                    "Cannot %s a request that is already rejected.".formatted(action));
        }
    }

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
