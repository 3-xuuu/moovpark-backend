package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttachableType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "attachments",
        indexes = @Index(name = "idx_attachable", columnList = "attachable_type, attachable_id"))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Attachment extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "attachable_type", nullable = false)
    private AttachableType attachableType;

    @Column(name = "attachable_id", nullable = false)
    private int attachableId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_type")
    private String fileType;

    @Nationalized
    private String description;

    @Column(name = "category")
    private String category;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "language")
    private String language;

    /**
     * Cờ "bắt buộc đọc" — CHỈ có nghĩa với row {@code attachableType=TRAINING_MATERIAL}.
     *
     * <p>WHY đặt trên Attachment (bảng dùng chung) thay vì entity riêng: training
     * material KHÔNG có entity riêng — nó là một Attachment với type=TRAINING_MATERIAL.
     * Cột default=false nên các loại attachment khác (lesson, certificate...) không
     * bị ảnh hưởng. SYSTEM_ADMIN bật/tắt để quyết định file nào CENTER buộc phải
     * đọc trước khi vận hành (onboarding gate).</p>
     */
    @Builder.Default
    @Column(name = "mandatory", nullable = false)
    private boolean mandatory = false;
}
