package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Ví điện tử (Wallet) — mỗi user (Partner/Teacher/Student/Parent) có một Wallet riêng.
 * WHY: Dùng BigDecimal cho Balance/PassPoint thay vì double để tránh lỗi làm tròn số thập phân
 *      trong các phép tính tài chính — đây là best practice bắt buộc với tiền tệ.
 */
@Entity
@Table(name = "wallets")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "teacher_id")
    private Integer teacherId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(precision = 18, scale = 2)
    private BigDecimal balance;

    @Column(name = "pass_point", precision = 18, scale = 2)
    private BigDecimal passPoint;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private String currency;

    // --- Relationships (RESTRICT — không auto-cascade delete Wallet) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id", insertable = false, updatable = false)
    private Teacher teacher;
}
