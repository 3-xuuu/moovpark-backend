package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Kết quả 1 dòng nguồn trong 1 pha (PREVIEW / COMMIT) của {@link MigrationJob}. */
@Entity
@Table(name = "migration_rows")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationRow {

    public enum Phase { PREVIEW, COMMIT }
    public enum Status { CREATE, LINK, DUPLICATE, ERROR, SKIPPED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Phase phase;

    private String sheet;

    @Column(name = "row_no", nullable = false)
    private int rowNo;

    /** Tên enum MigrationEntity (PARENT, STUDENT, ENROLLMENT, BALANCE, CREDITS, CLASS, TEACHER, LEAD). */
    @Column(name = "entity_type", nullable = false, length = 20)
    private String entityType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status;

    private String name;

    /** Bản tiếng Anh của kết quả — dự phòng cho API cũ / file Excel; FE hiển thị theo {@link #code}. */
    @Column(columnDefinition = "TEXT")
    private String message;

    /** Tên {@code MigrationMessage}. Null ở dòng ghi trước khi có cột này → FE dùng {@link #message}. */
    @Column(length = 40)
    private String code;

    /** Tham số của {@link #code} dạng JSON object tên → giá trị; null nếu không có tham số. */
    @Column(name = "params_json", columnDefinition = "TEXT")
    private String paramsJson;

    /** Bản ghi MoovOS đã tạo/gắn — nguồn cho rollback + đối soát. */
    @Column(name = "target_type", length = 20)
    private String targetType;

    @Column(name = "target_id")
    private Integer targetId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
