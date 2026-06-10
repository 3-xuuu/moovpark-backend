package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * TrainingMaterialRead — bản ghi "partner X đã đọc file đào tạo Y".
 *
 * <p>Bảng nối N-N giữa {@link Partner} và {@link Attachment} (type=TRAINING_MATERIAL),
 * phục vụ onboarding gate: CENTER phải tick "đã đọc" hết các file bắt buộc trước
 * khi dùng dashboard.</p>
 *
 * <p>WHY lưu attachmentId thô (Integer) thay vì @ManyToOne tới Attachment?
 *   Tránh kéo cả Attachment graph khi chỉ cần đếm/đối chiếu id. Status check chỉ
 *   so sánh tập id "đã đọc" với tập id "bắt buộc" — không cần load file body.
 *   Giảm coupling + tránh N+1 vô ích.</p>
 */
@Entity
@Table(name = "training_material_reads",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_training_read_partner_attachment",
                columnNames = {"partner_id", "attachment_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TrainingMaterialRead extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "attachment_id", nullable = false)
    private Integer attachmentId;
}
