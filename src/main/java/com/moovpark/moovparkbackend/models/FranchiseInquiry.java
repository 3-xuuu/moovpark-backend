package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.FranchiseInquiryStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * FranchiseInquiry — lead "Cơ hội nhượng quyền": khách quan tâm mở chi nhánh
 * gửi thông tin liên hệ qua trang public. Mirror {@link Consultation}.
 */
@Entity
@Table(name = "franchise_inquiries")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FranchiseInquiry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Nationalized
    @Column(nullable = false)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    @Nationalized
    @Column(length = 120)
    private String country;

    /** Tỉnh/Thành khách muốn mở nhượng quyền. */
    @Nationalized
    @Column(length = 120)
    private String province;

    /** Vốn dự kiến đầu tư (text tự do — "500tr", "1-2 tỷ"...). */
    @Nationalized
    @Column(name = "investment_capital", length = 120)
    private String investmentCapital;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(length = 100)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private FranchiseInquiryStatus status = FranchiseInquiryStatus.PENDING;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
