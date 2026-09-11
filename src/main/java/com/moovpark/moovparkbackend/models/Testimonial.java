package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Testimonial â€” danh gia tu phu huynh / hoc vien hien thi tren landing page.
 *
 * WHY tach bang rieng (khong gop vao reviews / feedbacks)?
 *   â†’ Reviews thuc te (do customer submit qua app/portal) co status, moderation,
 *     verified flag, link den booking thuc â€” schema phuc tap.
 *     Testimonials la "marketing-grade snippet" do partner curate de show cong
 *     khai â†’ schema toi gian, focus vao display + i18n.
 *
 * WHY co i18n cho customerRole + content?
 *   â†’ Tenant chay multilingual (en/vi/zh/th/id/ms). Phai dich noi dung de phu
 *     hop visitor â€” giong pattern Faq.questionI18n / Faq.answerI18n.
 */
@Entity
@Table(name = "testimonials")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Testimonial extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Ten phu huynh / hoc vien â€” KHONG i18n (proper noun). */
    @Column(name = "customer_name", nullable = false, columnDefinition = "VARCHAR(255)")
    private String customerName;

    /** Vai tro: "Phu huynh be Linh, 7 tuoi" / "Hoc vien lop 9". CO i18n. */
    @Column(name = "customer_role", columnDefinition = "VARCHAR(255)")
    private String customerRole;

    @Column(name = "customer_role_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> customerRoleI18n;

    /** URL avatar (relative path, dung getFileUrl o frontend de resolve). */
    @Column(columnDefinition = "TEXT")
    private String avatar;

    /** 1-5 stars. */
    @Column(nullable = false)
    @Builder.Default
    private Integer rating = 5;

    /** Noi dung review. CO i18n. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "content_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> contentI18n;

    /** Khoa hoc / chuong trinh lien quan (optional). KHONG i18n (thuong la ten brand). */
    @Column(columnDefinition = "VARCHAR(255)")
    private String program;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    /**
     * Nguon goc: "ADMIN" (admin tu curate) hoac "CUSTOMER" (visitor submit qua landing).
     *
     * WHY phan biet 2 source?
     *   â†’ Admin can biet review nao do khach gui de moderate (kiem tra noi dung,
     *     verify identity neu can). Tach source de admin filter trong panel.
     *   â†’ Submit tu CUSTOMER mac dinh isActive=false â†’ can admin approve moi
     *     hien len landing â†’ chong spam/abuse.
     */
    @Column(columnDefinition = "VARCHAR(20)")
    @Builder.Default
    private String source = "ADMIN";

    /**
     * Email cua khach (chi luu khi source=CUSTOMER) â€” dung de admin lien lac
     * verify hoac thong bao khi review duoc duyet. KHONG hien public.
     */
    @Column(name = "customer_email", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String customerEmail;
}
