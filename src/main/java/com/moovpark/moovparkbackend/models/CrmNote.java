package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/** Ghi chú của nhân viên về một khách, gồm cả cuộc gọi/Zalo/họp ghi tay. */
@Entity
@Table(name = "crm_notes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CrmNoteType type;

    @Nationalized
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_user_id", nullable = false)
    private Integer authorUserId;

    /** Thời điểm việc thực sự xảy ra (cuộc gọi lúc 9h), khác lúc nhân viên gõ vào. */
    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
