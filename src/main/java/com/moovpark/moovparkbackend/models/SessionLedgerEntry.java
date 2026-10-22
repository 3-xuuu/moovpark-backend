package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.math.BigDecimal;

/**
 * Một bút toán của sổ buổi học (V50). Bất biến: chỉ thêm, không sửa, không xoá — sửa sai bằng bút toán đảo.
 * Số dư của một thẻ = tổng {@link #quantity} các bút toán của thẻ đó.
 */
@Entity
@Table(name = "session_ledger")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    /** Thẻ bị cộng / trừ; null khi học viên không có thẻ (bút toán mồ côi, vẫn tính được số dư theo học viên + lớp). */
    @Column(name = "moov_pass_key_id")
    private Integer moovPassKeyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 24)
    private LedgerEntryType entryType;

    /** Có dấu: dương = cộng buổi, âm = trừ buổi. Không bao giờ 0. */
    @Column(nullable = false)
    private Integer quantity;

    /** Giá trị THỰC THU của lô PURCHASE / TRANSFER_IN, không chia bình quân với lô khác. Null = chưa định giá. */
    @Column(name = "lot_amount", precision = 18, scale = 2)
    private BigDecimal lotAmount;

    /** Đơn giá tham khảo; lotAmount giữ nguyên phần dư làm tròn. */
    @Column(name = "unit_price", precision = 24, scale = 8)
    private BigDecimal unitPrice;

    @Column(name = "lot_currency", length = 3)
    private String lotCurrency;

    /** Preserve paid-seat versus gift entitlement when a rounded slice has amount zero. */
    @Column(name="paid_lot")
    private Boolean paidLot;

    /** Lô gốc (PURCHASE hoặc TRANSFER_IN đã quyết toán); giữ nguồn tiền khi tái tục. */
    @Column(name = "source_lot_id")
    private Integer sourceLotId;

    @Column(name = "class_schedule_id")
    private Integer classScheduleId;

    @Column(name = "attendance_id")
    private Integer attendanceId;

    @Column(name = "ref_type", length = 32)
    private String refType;

    @Column(name = "ref_id")
    private Integer refId;

    @Column(length = 500)
    private String reason;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
