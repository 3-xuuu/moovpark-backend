package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Yêu cầu xuất dữ liệu cá nhân của một học viên (TC-C-17): có bản ghi, hạn tải và thời điểm tải. */
@Entity
@Table(name = "data_export_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class DataExportRequest extends BaseEntity {

    public enum Status { READY, EXPIRED }

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "requested_by_parent_id", nullable = false)
    private Integer requestedByParentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private Status status = Status.READY;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "downloaded_at")
    private LocalDateTime downloadedAt;
}
