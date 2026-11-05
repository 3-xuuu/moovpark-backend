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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout layout =
            com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout.LETTER;
    /** Ngôn ngữ của mẫu (vi, en...). Quyết định chữ cố định trong khung (chân thư, "Huỷ đăng ký"). */
    @Column(length = 10)
    private String locale;
    /** Nối các bản ngôn ngữ của cùng một mẫu. */
    @Column(name = "group_key", length = 60)
    private String groupKey;
    /** Dòng chữ xem trước hiện cạnh tiêu đề trong hộp thư. */
    @Nationalized
    @Column(length = 160)
    private String preheader;
    @Column(name = "hero_image_url", length = 500)
    private String heroImageUrl;
    @Nationalized
    @Column(name = "hero_alt", length = 200)
    private String heroAlt;
    @Nationalized
    @Column(name = "cta_label", length = 80)
    private String ctaLabel;
    /** JSON danh sách khối của khung BLOCKS; null với LETTER/NEWSLETTER. Đọc qua {@code CrmBlocks.parse}. */
    @Column(columnDefinition = "TEXT")
    private String blocks;

    @Column(name = "cta_url", length = 500)
    private String ctaUrl;
    @Column(name = "created_by_user_id", nullable = false)
    private Integer createdByUserId;

    /** Tăng mỗi lần sửa nội dung; client gửi expectedRevision để tránh ghi đè bản người khác vừa sửa. */
    @Version
    @Column(nullable = false)
    @Builder.Default
    private Integer revision = 0;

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
