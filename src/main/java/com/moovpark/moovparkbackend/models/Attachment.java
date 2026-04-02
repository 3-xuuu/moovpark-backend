package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttachableType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Attachment — Polymorphic file attachment.
 * <p>
 * WHY: .NET có 4 bảng attachment giống nhau (AssignmentAttachment, AssignmentSubmissionAttachment,
 * LessonAttachment, EstimateAttachment) — tất cả chỉ có (parentFK, fileUrl, fileType).
 * Gộp thành 1 bảng duy nhất dùng (attachableType + attachableId) pattern.
 */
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

    /**
     * WHY: Generic FK dùng polymorphic pattern thay vì 4 FK riêng biệt.
     * attachableType + attachableId xác định duy nhất entity cha.
     */
    @Column(name = "attachable_id", nullable = false)
    private int attachableId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_type")
    private String fileType;

    private String description;
}
