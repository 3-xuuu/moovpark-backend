package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 1 lần chuyển dữ liệu qua Migration Center (docs/MIGRATION_CENTER_PLAN.md đợt B).
 * Vòng đời: DRAFT → MAPPED → PREVIEWED → RUNNING → DONE | FAILED → ROLLED_BACK.
 * sheets_json / mapping_json / summary_json là JSON (Jackson), schema ở
 * {@code services.migration.MigrationModels}.
 */
@Entity
@Table(name = "migration_jobs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationJob {

    public enum Status { DRAFT, MAPPED, PREVIEWED, RUNNING, DONE, FAILED, ROLLED_BACK }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    /** Chi nhánh nhà cho HS/lớp tạo ra (root chọn); null = cấp chuỗi. */
    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(name = "source_system", length = 100)
    private String sourceSystem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    @Column(nullable = false)
    @Builder.Default
    private boolean strict = true;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_sha256", length = 64)
    private String fileSha256;

    @Column(name = "storage_path", length = 500)
    private String storagePath;

    @Column(name = "sheets_json", columnDefinition = "TEXT")
    private String sheetsJson;

    @Column(name = "mapping_json", columnDefinition = "TEXT")
    private String mappingJson;

    @Column(name = "summary_json", columnDefinition = "TEXT")
    private String summaryJson;

    @Column(name = "progress_done", nullable = false)
    private int progressDone;

    @Column(name = "progress_total", nullable = false)
    private int progressTotal;

    /** JSON {entity: {done, total}} — tiến độ ghi theo loại dữ liệu; null khi chưa chạy. */
    @Column(name = "progress_json", columnDefinition = "TEXT")
    private String progressJson;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    /** Last durable progress signal from the async worker; used to recover crashed jobs. */
    @Column(name = "heartbeat_at")
    private LocalDateTime heartbeatAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "rolled_back_at")
    private LocalDateTime rolledBackAt;
}
