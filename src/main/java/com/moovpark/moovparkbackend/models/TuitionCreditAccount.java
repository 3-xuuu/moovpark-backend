package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** Stable lock row; the balance remains the sum of immutable ledger entries. */
@Entity @Table(name="tuition_credit_accounts")
@Getter @NoArgsConstructor
public class TuitionCreditAccount {
    @Id @Column(name="student_id") private Integer studentId;
    @Column(name="root_tenant_id",nullable=false) private Integer rootTenantId;
}
