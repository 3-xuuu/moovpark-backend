package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.Map;

/**
 * Năm học của trung tâm (V46). Khoảng ngày tuỳ ý — tháng 1–12, 9–6, 4–3 — nên không suy ra từ năm dương lịch.
 * Neo ở root tenant: chi nhánh dùng chung lịch của trung tâm mẹ.
 */
@Entity
@Table(name = "academic_years")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademicYear extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "name_i18n", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> nameI18n;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;
}
