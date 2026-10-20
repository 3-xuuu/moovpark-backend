package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Học vụ xác nhận một buổi dạy để trả lương (A10-01/Q16): buổi giáo viên quên check-in, hoặc buổi dạy thay. Một buổi có tối đa
 * một xác nhận; có xác nhận thì người được trả là {@code paidTeacherId}, bất kể check-in.
 */
@Entity
@Table(name = "payroll_session_confirmations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollSessionConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "class_schedule_id", nullable = false)
    private Integer classScheduleId;

    @Column(name = "paid_teacher_id", nullable = false)
    private Integer paidTeacherId;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "confirmed_by_user_id", nullable = false)
    private Integer confirmedByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
