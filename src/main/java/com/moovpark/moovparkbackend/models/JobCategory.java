package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * JobCategory — taxonomy nganh nghe/vi tri (5 khoi, xem migration
 * V20260804_01__create_job_categories.sql cho ly do thiet ke). Dung chung cho
 * Staff (job_category_id), Teacher (job_category_id) va JobPost (recruitment).
 */
@Entity
@Table(name = "job_categories")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobCategory extends BaseEntity {

    @Column(name = "group_code", nullable = false, length = 30)
    private String groupCode;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> nameI18n;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private JobCategoryTrack track = JobCategoryTrack.STAFF;

    /** Goi y StaffRole luc tao Staff/hire — NULL neu track=TEACHER hoac khong role nao khop ngu nghia. */
    @Enumerated(EnumType.STRING)
    @Column(name = "default_staff_role", length = 20)
    private StaffRole defaultStaffRole;

    /** false = khong tao User/login (nhan su thuan — vd tap vu/bao tri/thu kho). */
    @Column(name = "needs_system_account", nullable = false)
    @Builder.Default
    private boolean needsSystemAccount = true;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;

    /** Tra ten theo lang, fallback name_i18n["vi"] roi toi cot `name` goc. */
    public String resolveName(String lang) {
        if (nameI18n != null && lang != null && nameI18n.containsKey(lang)) {
            return nameI18n.get(lang);
        }
        if (nameI18n != null && nameI18n.containsKey("vi")) {
            return nameI18n.get("vi");
        }
        return name;
    }
}
