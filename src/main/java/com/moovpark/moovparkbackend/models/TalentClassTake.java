package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/** Một lượt "Nhận lớp" (V181). Duy nhất theo (lớp, loại, bên nhận). */
@Entity
@Table(name = "talent_class_takes")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class TalentClassTake extends BaseEntity {
    @Column(nullable = false) private Integer classId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private TalentClassTakerType takerType;
    /** partners.id (EMPLOYER) hoặc talent_profiles.id (TUTOR). */
    @Column(nullable = false) private Integer takerRef;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 15) @Builder.Default
    private TalentClassTakeStatus status = TalentClassTakeStatus.PENDING;
    private Integer jobPostId;
}
