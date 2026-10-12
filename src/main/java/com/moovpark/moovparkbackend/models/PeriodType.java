package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * Loại kỳ do trung tâm tự định nghĩa (Học kỳ, Trimestre, Quarter, Giữa kỳ...). Không phải enum cứng vì số kỳ và tên kỳ
 * khác nhau theo nước (V46).
 */
@Entity
@Table(name = "period_types")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodType extends BaseEntity {

    /** Mã loại kỳ mà hệ thống tự tạo cho kỳ sinh theo lớp. */
    public static final String COURSE_CODE = "COURSE";

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(name = "label_i18n", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> labelI18n;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;
}
