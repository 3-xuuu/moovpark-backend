package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CustomFieldType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Định nghĩa trường tuỳ biến của học bạ theo trung tâm mẹ (V67). Không xoá cứng: tắt {@code active} để phiếu cũ vẫn đọc được giá trị. */
@Entity
@Table(name = "custom_field_defs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomFieldDef {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(nullable = false, length = 16)
    @Builder.Default
    private String scope = "REPORT";

    @Column(nullable = false, length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private CustomFieldType type;

    /** Null = giáo viên nhập; có giá trị = hệ thống tự lấy khi lưu/nộp phiếu. */
    @Column(length = 40)
    private String source;

    /** Nhãn theo ngôn ngữ {vi: ..., en: ...}; ngôn ngữ thiếu rơi về tiếng Anh rồi ngôn ngữ đầu tiên. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, String> label = new LinkedHashMap<>();

    @Column(nullable = false)
    private boolean required;

    /** Chỉ cho SELECT: danh sách lựa chọn, mỗi lựa chọn {value, label{ngôn ngữ}}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private List<Option> options = new ArrayList<>();

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    public record Option(String value, Map<String, String> label) {}
}
