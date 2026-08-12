package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "branch_payroll_proposals")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class BranchPayrollProposal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "root_partner_id", nullable = false) private Integer rootPartnerId;
    @Column(name = "branch_id", nullable = false) private Integer branchId;
    @Column(name = "staff_id", nullable = false) private Integer staffId;
    @Column(nullable = false) private LocalDate period;
    @Enumerated(EnumType.STRING) @Column(name = "item_type", nullable = false, length = 20)
    private PayrollItemType itemType;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal amount;
    @Column(length = 200) private String label;
    @Column(length = 500) private String note;
    @Column(nullable = false, length = 20) @Builder.Default private String status = "PENDING";
    @Column(name = "created_by") private Integer createdBy;
    @Column(name = "created_at") private LocalDateTime createdAt;
    @Column(name = "reviewed_by") private Integer reviewedBy;
    @Column(name = "reviewed_at") private LocalDateTime reviewedAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
