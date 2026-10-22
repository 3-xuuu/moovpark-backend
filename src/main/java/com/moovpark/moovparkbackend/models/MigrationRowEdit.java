package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Chỉnh sửa người dùng gõ tay cho 1 dòng nguồn của {@link MigrationJob} (sửa lỗi ngay trên màn hình).
 * File gốc không bị đổi: engine phủ {@link #valuesJson} lên giá trị đọc từ file theo (sheet, rowNo).
 */
@Entity
@Table(name = "migration_row_edits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationRowEdit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    /** Tên sheet; "" nếu nguồn không có tên sheet (cột NOT NULL để khoá duy nhất (job, sheet, row) hoạt động). */
    @Column(nullable = false)
    @Builder.Default
    private String sheet = "";

    @Column(name = "row_no", nullable = false)
    private int rowNo;

    /** JSON object MigrationField.key → giá trị mới (rỗng = xoá trường). */
    @Column(name = "values_json", columnDefinition = "TEXT", nullable = false)
    private String valuesJson;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}
