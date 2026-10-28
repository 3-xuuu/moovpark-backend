package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/** Việc cần làm của sales với một khách (gọi lại, gửi báo giá...). Mở = {@code doneAt} NULL. */
@Entity
@Table(name = "crm_tasks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Nationalized
    @Column(nullable = false)
    private String title;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "assignee_user_id", nullable = false)
    private Integer assigneeUserId;

    @Column(name = "created_by_user_id", nullable = false)
    private Integer createdByUserId;

    @Column(name = "done_at")
    private LocalDateTime doneAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
