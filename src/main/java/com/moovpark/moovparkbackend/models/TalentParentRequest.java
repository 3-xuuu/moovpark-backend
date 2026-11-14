package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "talent_parent_requests")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class TalentParentRequest extends BaseEntity {
    @Column(nullable = false) private Integer partnerId;
    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentName;
    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentPhone;
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String parentEmail;
    @Column(nullable = false, length = 120) private String subject;
    @Column(nullable = false, length = 80) private String gradeLevel;
    @Column(nullable = false, length = 200) private String schedule;
    @Column(nullable = false, length = 300) private String location;
    @Column(nullable = false, length = 120) private String budget;
    @Column(columnDefinition = "TEXT") private String note;
    @Column(nullable = false, length = 20) @Builder.Default private String status = "PENDING";
    private Integer jobPostId;
    @Column(nullable = false) private java.time.LocalDateTime consentedAt;
}
