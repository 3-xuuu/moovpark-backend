package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Tìm kiếm việc đã lưu của ứng viên, cùng tham số với GET /api/public/job-posts (V183). Token huỷ chỉ lưu SHA-256. */
@Entity
@Table(name = "talent_saved_searches")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class TalentSavedSearch extends BaseEntity {
    @Column(nullable = false) private Integer talentProfileId;
    @Column(length = 120) private String name;
    @Column(length = 100) private String keyword;
    @Column(length = 10) private String country;
    @Column(length = 120) private String province;
    @Column(length = 30) private String groupCode;
    @Enumerated(EnumType.STRING) @Column(length = 20) private EmploymentType employmentType;
    @Column(length = 60) private String subject;
    @Column(length = 30) private String gradeLevel;
    private Double latitude;
    private Double longitude;
    private Integer radiusKm;
    @Column(nullable = false) private boolean online;
    @Column(nullable = false) private boolean notify;
    @Column(length = 64) private String unsubscribeTokenHash;
    private LocalDateTime lastNotifiedAt;
}
