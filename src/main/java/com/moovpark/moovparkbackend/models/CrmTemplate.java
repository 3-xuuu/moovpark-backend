package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Mẫu thư của CRM. {@code bodyMarkdown} dùng biến {@code {{center_name}}} và {@code {{contact_name}}};
 * render sang HTML ở {@code CrmTemplateRenderer} (escape mọi giá trị chèn vào).
 */
@Entity
@Table(name = "crm_templates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Nationalized
    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CrmTemplateKind kind;

    @Nationalized
    @Column(nullable = false)
    private String subject;

    @Nationalized
    @Column(name = "body_markdown", nullable = false, columnDefinition = "TEXT")
    private String bodyMarkdown;

    @Column(name = "created_by_user_id", nullable = false)
    private Integer createdByUserId;

    /** Lưu trữ thay vì xoá: thư đã gửi vẫn trỏ về template này. */
    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
