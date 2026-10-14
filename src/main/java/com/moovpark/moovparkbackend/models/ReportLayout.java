package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.models.enums.ReportLayoutScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Layout học bạ của một trung tâm mẹ (V68). {@link #layout} là JSON văn bản, được kiểm cấu trúc ở {@code ReportLayoutService}. */
@Entity
@Table(name = "report_layouts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportLayout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private ReportLayoutScope scope = ReportLayoutScope.ROOT;

    @Column(name = "scope_id", nullable = false)
    private Integer scopeId;

    @Column(name = "lineage_id", nullable = false)
    private UUID lineageId;

    @Column(nullable = false)
    @Builder.Default
    private int version = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private FrameworkStatus status = FrameworkStatus.DRAFT;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String layout;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "published_by_user_id")
    private Integer publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
