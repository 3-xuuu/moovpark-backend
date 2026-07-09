package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Kịch bản trả lời soạn sẵn — SALES / lễ tân chèn vào chat hoặc ghi chú tư vấn.
 *
 * <p>WHY: câu trả lời hay nhất cho "học phí bao nhiêu" hiện nằm trong đầu một người,
 * và biến mất khi họ nghỉ việc. Bảng này biến nó thành tài sản của trường.</p>
 *
 * <p>{@code partnerId} = node SỞ HỮU (root hoặc chi nhánh), giống {@link Lead}. Root
 * thấy cả cây nhờ query OR-children; chi nhánh chỉ thấy của mình.</p>
 */
@Entity
@Table(name = "message_templates")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Nhóm tự do (học phí / lịch học / học thử…). Null = chưa phân nhóm. */
    @Column(length = 50)
    private String category;

    @Nationalized
    @Column(nullable = false, length = 200)
    private String title;

    @Nationalized
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    /** Nhỏ hơn = lên trước. */
    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    /** Tắt tạm mà không mất nội dung (bảng giá cũ, chương trình hết hạn). */
    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    /**
     * Số lần được chèn. Đây là chỉ số duy nhất phân biệt kịch bản thật sự hữu ích
     * với kịch bản chủ trường nghĩ là hữu ích.
     */
    @Column(name = "usage_count", nullable = false)
    @Builder.Default
    private Integer usageCount = 0;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
