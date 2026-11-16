package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/**
 * CertificateStudent — chứng chỉ đã cấp cho 1 học sinh.
 *
 * <p>Hai dạng cùng tồn tại trong 1 bảng:</p>
 * <ul>
 *   <li><b>Upload tay (legacy):</b> {@code image} set, {@code templateId} null —
 *       admin scan/chụp chứng chỉ thật rồi tải lên.</li>
 *   <li><b>GENERATED (V20260604):</b> {@code templateId} set + snapshot
 *       {@code recipientName/className/courseName/awardDate} — render PDF từ
 *       {@link CertificateTemplate}. {@code image} null.</li>
 * </ul>
 *
 * <p>WHY snapshot thay vì join sống tới Student/Class: chứng chỉ là tài liệu
 * pháp lý — phải "đóng băng" tên HS/lớp tại thời điểm cấp, HS đổi tên hay lớp
 * bị xoá về sau không được làm sai chứng chỉ đã phát.</p>
 */
@Entity
@Table(name = "certificate_students")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CertificateStudent extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private int studentId;

    private String title;
    private String image;

    // --- GENERATED certificate (V20260604) ---
    // templateId null => chứng chỉ upload tay legacy.
    @Column(name = "template_id")
    private Integer templateId;

    @Column(name = "recipient_name")
    private String recipientName;

    // Lớp được cấp chứng chỉ (V20260604_02) — chặn cấp trùng cùng HS+lớp.
    // Null = upload tay / generated cũ chưa gắn lớp.
    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "class_name")
    private String className;

    @Column(name = "course_name")
    private String courseName;

    @Column(name = "award_date")
    private LocalDate awardDate;

    /** Mã tra cứu công khai (V64), dạng XXXX-XXXX-XXXX; null với chứng chỉ upload tay hoặc cấp trước V64. */
    /** Lý do cấp cho học viên NOT_COMPLETED (ghi đè có chủ đích). Null = cấp bình thường. */
    @Column(name = "eligibility_override_reason", length = 500)
    private String eligibilityOverrideReason;

    @Column(name = "verification_code", length = 16)
    private String verificationCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;
}
