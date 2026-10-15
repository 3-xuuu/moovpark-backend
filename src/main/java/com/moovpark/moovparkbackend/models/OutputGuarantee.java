package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Cam kết đầu ra của một học viên ở một lớp (V73, docs/VONG_DOI_HOC_VIEN_PLAN.md L4). Điều kiện được chụp lúc chốt kết quả cuối
 * khoá; kết quả đầu ra do trung tâm ghi trước {@link #resultDeadline}.
 */
@Entity
@Table(name = "output_guarantees")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutputGuarantee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private GuaranteeStatus status = GuaranteeStatus.TRACKING;

    /** Học viên đủ mọi điều kiện cam kết lúc chốt kết quả (chuyên cần, bài tập, xếp loại). */
    @Column(name = "conditions_met", nullable = false)
    private boolean conditionsMet;

    /** Chi tiết từng điều kiện lúc chốt: số đo, ngưỡng, đạt hay không, danh sách điều kiện hụt ({@code failed}). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode conditions;

    @Column(name = "result_deadline", nullable = false)
    private LocalDate resultDeadline;

    @Column(name = "result_recorded_at")
    private LocalDateTime resultRecordedAt;

    @Column(name = "result_note", length = 500)
    private String resultNote;

    @Column(name = "result_evidence_url", length = 500)
    private String resultEvidenceUrl;

    @Column(name = "result_by_user_id")
    private Integer resultByUserId;

    /** Hạn dùng quyền học lại miễn phí (chỉ có khi {@link GuaranteeStatus#RETAKE_GRANTED}). */
    @Column(name = "retake_valid_until")
    private LocalDate retakeValidUntil;

    /** Đơn 0 đồng đã tạo khi dùng quyền học lại. */
    @Column(name = "retake_registration_id")
    private Integer retakeRegistrationId;

    @Column(name = "deadline_reminded_at")
    private LocalDateTime deadlineRemindedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
