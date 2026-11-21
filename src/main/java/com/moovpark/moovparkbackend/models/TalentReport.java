package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Một báo cáo của khách vào một tin, hồ sơ gia sư hoặc lớp phụ huynh (V185). Người báo cáo chỉ lưu dạng băm một chiều. */
@Entity
@Table(name = "talent_reports")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentReport extends BaseEntity {

    @Column(name = "target_type", nullable = false, length = 12)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Integer targetId;

    @Column(name = "reporter_hash", nullable = false, length = 64)
    private String reporterHash;

    @Column(name = "reason", nullable = false, length = 20)
    private String reason;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_user_id")
    private Integer resolvedByUserId;
}
