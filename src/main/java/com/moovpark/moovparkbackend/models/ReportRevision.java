package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.models.enums.RevisionAction;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Một dòng nhật ký bất biến của {@link PeriodReport} (V47): mỗi lần nộp, duyệt (từng bước), trả lại, đính chính, công bố.
 * {@link #content} là nội dung ĐẦY ĐỦ tại thời điểm đó; không bao giờ sửa sau khi ghi.
 */
@Entity
@Table(name = "report_revisions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "report_id", nullable = false)
    private Integer reportId;

    @Column(name = "revision_no", nullable = false)
    private Integer revisionNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RevisionAction action;

    @Column(name = "approval_step")
    private Integer approvalStep;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "TEXT")
    private Content content;

    @Column(length = 500)
    private String reason;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    /** Chuỗi chữ ký đã chụp tại revision này. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "signature_chain", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<ReportSignature> signatureChain = new ArrayList<>();

    /** JSON layout đang công bố lúc duyệt cuối; chỉ revision APPROVE có giá trị. */
    @Column(name = "layout_snapshot", columnDefinition = "TEXT")
    private String layoutSnapshot;

    /** SHA-256 của nội dung, chữ ký, layout và danh tính revision. */
    @Column(name = "content_hash", length = 64)
    private String contentHash;

    /** Mã ngẫu nhiên không đoán được dùng cho QR tra cứu công khai. */
    @Column(name = "verification_code", length = 36, unique = true)
    private String verificationCode;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Nội dung phiếu tại một thời điểm: đủ để dựng lại phiếu, PDF và radar mà không đọc dòng đang sửa. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Content {
        private Integer reportTemplateId;
        /** Khung đánh giá + điểm nhập + kết quả tính tại thời điểm này (V56); null với phiếu theo mẫu cũ. */
        private Integer frameworkId;
        @Builder.Default
        private List<AssessmentEngine.Entry> frameworkEntries = new ArrayList<>();
        private AssessmentEngine.Output frameworkResults;
        @Builder.Default
        private java.util.Map<String, Object> customFields = new java.util.LinkedHashMap<>();
        private String level;
        private String comment;
        @Builder.Default
        private List<Report.ReportDetailInfo> results = new ArrayList<>();
        private boolean aiDraftUsed;
        private BigDecimal aiDraftEditRatio;
        @Builder.Default
        private List<String> aiStrengths = new ArrayList<>();
        @Builder.Default
        private List<String> aiImprovements = new ArrayList<>();
        @Builder.Default
        private List<String> aiNextSteps = new ArrayList<>();
        /** Nhận xét theo môn (mã mục cấp 1 → chữ) tại thời điểm này (V77). */
        @Builder.Default
        private java.util.Map<String, String> subjectComments = new java.util.LinkedHashMap<>();
        /**
         * Chuyên cần chụp lúc duyệt cuối (A7-01); chỉ revision APPROVE có giá trị. NON_NULL để revision cũ và các
         * revision khác không có khoá này trong JSON — nếu không, mã băm của bản đã ký trước đây sẽ đổi khi dựng lại.
         */
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private AttendanceSnapshot attendance;
    }

    /** Số buổi có mặt / vắng / có phép của học viên trong kỳ tại thời điểm duyệt. */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceSnapshot {
        private int present;
        private int absent;
        private int excused;
    }
}
