package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TranslationJobStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Một lần admin bấm "Dịch sang <ngôn ngữ>" (hoặc "Dịch lại" một hàng ở trang duyệt).
 *
 * <p>WHY lưu job vào DB thay vì giữ trong RAM? FE poll tiến độ qua nhiều request và nhiều instance backend;
 * DB cũng là nơi index unique chặn bấm hai lần chạy trùng.</p>
 *
 * <p>Phạm vi: {@code partnerId} null = nội dung hệ thống (Academy, gói dịch vụ). {@code targetLang} null = mọi ngôn
 * ngữ dịch của phạm vi. {@code entityType/entityId/fieldName} khác null = chỉ một field (nút "Dịch lại" ở trang duyệt).</p>
 */
@Entity
@Table(name = "translation_jobs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TranslationJob extends BaseEntity {

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "target_lang", length = 8)
    private String targetLang;

    @Column(name = "entity_type", length = 40)
    private String entityType;

    @Column(name = "entity_id")
    private Integer entityId;

    @Column(name = "field_name", length = 100)
    private String fieldName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private TranslationJobStatus status = TranslationJobStatus.QUEUED;

    /** Số (field × ngôn ngữ) cần dịch lúc job bắt đầu. */
    @Column(nullable = false)
    @Builder.Default
    private int total = 0;

    @Column(nullable = false)
    @Builder.Default
    private int done = 0;

    @Column(nullable = false)
    @Builder.Default
    private int failed = 0;

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(columnDefinition = "TEXT")
    private String error;
}
