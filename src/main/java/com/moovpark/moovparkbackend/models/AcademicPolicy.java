package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "academic_policies")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class AcademicPolicy extends BaseEntity {
    @Column(name = "root_tenant_id", nullable = false) private Integer rootTenantId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12) private AcademicPolicyScope scope;
    @Column(name = "scope_id", nullable = false) private Integer scopeId;
    @Column(name = "lineage_id", nullable = false) private UUID lineageId;
    @Column(nullable = false) private int version;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    @Builder.Default private FrameworkStatus status = FrameworkStatus.DRAFT;
    @Column(name = "pack_key", length = 64) private String packKey;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false, columnDefinition = "TEXT") private JsonNode policy;
    @Column(name = "published_at") private LocalDateTime publishedAt;
    @Column(name = "published_by_user_id") private Integer publishedByUserId;
    @Column(name = "created_by_user_id") private Integer createdByUserId;
}
