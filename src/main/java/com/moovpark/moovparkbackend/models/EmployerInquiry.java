package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EmployerInquiryStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

/**
 * Lead "trung tâm muốn đăng tin tuyển dụng" — talent.moovpark.com/employer.
 * Không gắn partner_id — xem V20260803_02__create_employer_inquiries.sql.
 */
@Entity
@Table(name = "employer_inquiries")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmployerInquiry extends BaseEntity {

    @Nationalized
    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    @Nationalized
    @Column(name = "center_name", nullable = false, length = 200)
    private String centerName;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EmployerInquiryStatus status = EmployerInquiryStatus.NEW;
}
