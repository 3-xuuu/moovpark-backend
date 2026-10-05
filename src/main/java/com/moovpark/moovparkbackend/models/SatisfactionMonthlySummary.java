package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "satisfaction_monthly_summaries")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class SatisfactionMonthlySummary extends BaseEntity {
    @Column(name = "root_tenant_id", nullable = false) private Integer rootTenantId;
    @Column(name = "branch_id") private Integer branchId;
    @Column(name = "summary_month", nullable = false) private LocalDate summaryMonth;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "top_praises", nullable = false, columnDefinition = "jsonb") @Builder.Default private List<String> topPraises = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "recurring_issues", nullable = false, columnDefinition = "jsonb") @Builder.Default private List<String> recurringIssues = new ArrayList<>();
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "representative_source_ids", nullable = false, columnDefinition = "jsonb") @Builder.Default private List<String> representativeSourceIds = new ArrayList<>();
    private String model;
    @Column(name = "prompt_tokens") private Integer promptTokens;
    @Column(name = "completion_tokens") private Integer completionTokens;
}
