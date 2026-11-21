package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Một lần giao gia sư tuyển qua Talent vào một lớp (V95). Căn cứ duy nhất để biết buổi nào bị tính phí: buổi thuộc
 * {@link #classId}, do {@link #teacherId} dạy, trong {@code [validFrom, validTo]}. {@link #endedAt} chỉ đánh dấu đã kết thúc hợp tác (gia sư bị gỡ khỏi lớp); job quét phí không lọc theo cột này.
 * {@link #sessionFee} (căn cứ tính phí) và {@link #feeRateBps} là ảnh chụp lúc giao lớp.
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
     * Căn cứ tính phí mỗi buổi, đơn vị nhỏ nhất của {@link #currencyCode}. Từ 2026-10-23 là lương gia sư mỗi buổi (trước đó là
     * học phí/buổi theo TRD); tên cột giữ nguyên để không phải đổi schema.
     */
    @Column(name = "session_fee", nullable = false)
    private long sessionFee;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    /** Mức phí theo basis point: 500 = 5%. */
    @Column(name = "fee_rate_bps", nullable = false)
    private int feeRateBps;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    /** {@code null} = không hạn. */
    @Column(name = "valid_to")
    private LocalDate validTo;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    /** Phí của một buổi, làm tròn tới đơn vị nhỏ nhất. */
    public long feePerSession() {
        // Số nguyên, làm tròn nửa lên: tránh sai số dấu phẩy động trên tiền.
        return (sessionFee * feeRateBps + 5_000L) / 10_000L;
    }
}
