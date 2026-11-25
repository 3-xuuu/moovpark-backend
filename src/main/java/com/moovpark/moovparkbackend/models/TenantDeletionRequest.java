package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** TC-F-13: a tenant owner's request to delete/deactivate the whole tenant. */
@Entity
@Table(name = "tenant_deletion_requests")
@Getter
@Setter
@NoArgsConstructor
public class TenantDeletionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "requested_by_user_id", nullable = false)
    private Integer requestedByUserId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(nullable = false, length = 12)
    private String status = "PENDING";

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_user_id")
    private Integer resolvedByUserId;

    @Column(name = "resolution_note", columnDefinition = "TEXT")
    private String resolutionNote;

    /** TC-M-18: set once the hard-purge job has removed the tenant's data (null = still inside the retention window). */
    @Column(name = "purged_at")
    private LocalDateTime purgedAt;

    @Column(name = "purge_summary", columnDefinition = "TEXT")
    private String purgeSummary;

    @Column(name = "purge_error", columnDefinition = "TEXT")
    private String purgeError;
}
