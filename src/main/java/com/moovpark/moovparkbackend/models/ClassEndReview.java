package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Đợt rà soát cuối khoá của một lớp theo khoá (V63). Job mở khi quá ngày kết thúc; học vụ chốt kết quả hoàn thành. */
@Entity
@Table(name = "class_end_reviews")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassEndReview {
    public static final String OPEN = "OPEN";
    public static final String COMPLETED = "COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "class_id", nullable = false, unique = true)
    private Integer classId;

    @Column(nullable = false, length = 12)
    @Builder.Default
    private String status = OPEN;

    @Column(name = "opened_at", nullable = false)
    @Builder.Default
    private LocalDateTime openedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "completed_by_user_id")
    private Integer completedByUserId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private JsonNode summary;
}
