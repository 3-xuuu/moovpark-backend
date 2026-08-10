package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * AcademyCertificate — chứng chỉ cấp khi hoàn thành 1 khoá Academy.
 *
 * <p>WHY snapshot {@code recipientName}/{@code courseTitle} thay vì join sống?
 * Giống {@link CertificateStudent}: chứng chỉ là bằng chứng tại MỘT thời điểm.
 * Người học đổi tên hay khoá được đổi tiêu đề về sau không được phép làm sai
 * chứng chỉ đã cấp.</p>
 *
 * <p>WHY unique theo {@code enrollmentId}? Một lượt ghi danh cấp đúng một chứng
 * chỉ. Bỏ tick rồi học lại không được đẻ thêm bản mới.</p>
 */
@Entity
@Table(name = "academy_certificates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyCertificate extends BaseEntity {

    @Column(name = "enrollment_id", nullable = false, unique = true)
    private Integer enrollmentId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "course_id", nullable = false)
    private Integer courseId;

    /** Mã tra cứu in trên chứng chỉ, vd "MPA-2026-000123". */
    @Column(name = "certificate_no", nullable = false, unique = true, length = 40)
    private String certificateNo;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "course_title")
    private String courseTitle;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    /** Điểm bài thi cuối khoá tại thời điểm cấp. Null nếu khoá không có final exam. */
    @Column(name = "final_score")
    private Integer finalScore;
}
