package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Lịch sử 1 lần COMMIT import Excel (preview không ghi).
 *
 * <p>mode STRICT = từ chối ghi nếu còn dòng lỗi (mặc định); LENIENT = bỏ qua dòng lỗi.
 * status REJECTED = STRICT + còn lỗi → không ghi gì, vẫn lưu vết để biết user đã thử.
 *
 * <p>Đợt B (Migration Center) mở rộng bảng này thành job nền có progress/rollback —
 * không tạo bảng thứ 2.
 */
@Entity
@Table(name = "import_jobs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportJob {

    public enum Mode { STRICT, LENIENT }
    public enum Status { COMMITTED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ImportJobKind kind;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_sha256", length = 64)
    private String fileSha256;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Mode mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status;

    @Column(name = "rows_total", nullable = false)
    private int rowsTotal;

    @Column(name = "created_count", nullable = false)
    private int createdCount;

    @Column(name = "linked_count", nullable = false)
    private int linkedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
