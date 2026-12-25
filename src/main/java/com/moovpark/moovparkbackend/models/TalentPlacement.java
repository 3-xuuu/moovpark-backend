package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.services.talentwallet.CreditConversion;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Một lần giao gia sư tuyển qua Talent vào một lớp (V95). Căn cứ duy nhất để biết buổi nào bị tính phí: buổi thuộc
 * {@link #classId}, do {@link #teacherId} dạy, trong {@code [validFrom, validTo]}. {@link #endedAt} chỉ đánh dấu đã kết thúc hợp tác (gia sư bị gỡ khỏi lớp); job quét phí không lọc theo cột này.
 * {@link #sessionFee} (lương buổi) và {@link #feePoints} là ảnh chụp lúc giao lớp.
 */
@Entity
@Table(name = "talent_placements")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPlacement extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    /** Lớp giao lúc Hired; null = Hired chưa giao lớp. Phí không phụ thuộc lớp này (xem TalentFeeSweepJob). */
    @Column(name = "class_id")
    private Integer classId;

    @Column(name = "job_application_id")
    private Integer jobApplicationId;

    /**
     * Lương gia sư mỗi buổi lúc giao lớp, đơn vị nhỏ nhất của {@link #currencyCode}. Từ 2026-12-25 chỉ để tham khảo, phí không
     * tính theo số này nữa (xem {@link #feePerSession()}).
     */
    @Column(name = "session_fee", nullable = false)
    private long sessionFee;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    /** Phí mỗi buổi tính bằng Point, quy ra tiền theo {@link CreditConversion}. */
    @Column(name = "fee_points", nullable = false)
    private int feePoints;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    /** {@code null} = không hạn. */
    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    /** Phí của một buổi, đơn vị nhỏ nhất của {@link #currencyCode}. Cố định theo Point, không theo lương buổi. */
    public long feePerSession() {
        return CreditConversion.toMinor(currencyCode, feePoints);
    }
}
