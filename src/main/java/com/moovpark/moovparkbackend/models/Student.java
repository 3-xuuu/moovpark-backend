package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.Gender;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Student â€” Há»c sinh thuá»™c 1 Partner, cÃ³ thá»ƒ Ä‘Æ°á»£c gáº¯n vá»›i Parent.
 */
@Entity
@Table(name = "students")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Student extends BaseEntity {

    @Column(name = "parent_id")
    private Integer parentId;

    /** Hạn chế đón trẻ (vd. quyết định của toà: ai không được đón). Nhân viên đọc trước khi cho bé về (A9-01). */
    @Column(name = "pickup_restriction_note", columnDefinition = "TEXT")
    private String pickupRestrictionNote;

    /**
     * Root tenant cua student = id cua Complex/Center cha.
     *
     * WHY pool student o root thay vi gan moi zone?
     * -> Student la cross-zone: 1 HS enroll Class o zone A + Class o zone B
     *    -> tu dong cross-zone qua bang StudentClass.
     * -> Zone xem "students cua minh" = JOIN qua StudentClass + ClassEntity.partnerId
     *    (= zoneId). Root xem "all students" = WHERE root_tenant_id = currentRoot.
     */
    /**
     * NULL = legacy student chua duoc gan rootTenant (sau migration V20260514).
     * Service tao moi PHAI set rootTenantId; query list pool phai filter IS NOT NULL.
     */
    @Column(name = "root_tenant_id")
    private Integer rootTenantId;

    /**
     * Branch delegation (Phase 5): "center nhà" của HS — zone sở hữu chính.
     * NULL = HS cấp chuỗi (root tạo, chưa gán chi nhánh). Non-null = zone nhà.
     * Zone thấy HS khi branch_id = zone (nhà) HOẶC HS enroll lớp của zone (khách).
     * rootTenantId vẫn = Complex/Center (pool chung, cho phép học chéo zone).
     */
    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "full_name", columnDefinition = "VARCHAR(255)")
    private String fullName;

    @Enumerated(EnumType.ORDINAL)
    @Column(name = "gt")
    @Builder.Default
    private Gender gender = Gender.MALE;

    /**
     * Căn cước công dân. Mã hoá at rest (AES-256-GCM) — PII nhạy cảm nhất trên
     * Student, không dùng cho tra cứu/search ở đâu trong codebase.
     */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String cccd;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    /** Dưới tuổi này không hiển thị CCCD (A13-04/Q38). Chưa biết ngày sinh coi như dưới tuổi: ẩn cho an toàn. */
    public static final int CCCD_VISIBLE_FROM_AGE = 14;

    /**
     * CCCD để đưa ra màn hình/API; null với học viên dưới {@value #CCCD_VISIBLE_FROM_AGE} tuổi. Giáo viên và lễ tân
     * không cần số này để dạy hay điểm danh, và trẻ nhỏ thường chưa có CCCD hợp lệ — dữ liệu dư là rủi ro pháp lý.
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getCccdForDisplay() {
        if (cccd == null || dateOfBirth == null
                || java.time.Period.between(dateOfBirth, LocalDate.now()).getYears() < CCCD_VISIBLE_FROM_AGE) {
            return null;
        }
        return cccd;
    }

    @Nationalized
    private String status;

    /** JSON mÃ´ táº£ má»Ÿ rá»™ng */
    @Column(name = "description_json", columnDefinition = "TEXT")
    private String descriptionJson;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    @JsonIgnore
    @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();
}
