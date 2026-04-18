package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ComplexEvent — showcase event/service card trên landing page Complex.
 *
 * Áp dụng cho cả:
 *  - Dịch vụ luôn sẵn sàng (tiệc sinh nhật, tổ chức party) → startDate/endDate = null
 *  - Event theo lịch (Sports Day, Family Day, Halloween, Workshop chuyên đề) → có khung thời gian
 *
 * WHY không có eventType enum?
 * -> Tất cả chỉ là card showcase + CTA liên hệ. FE render giống nhau,
 *    khác biệt duy nhất là có/không có thời gian. Thêm enum = over-engineering,
 *    tăng độ phức tạp filter mà không mang lại giá trị.
 *
 * WHY null-safe startDate/endDate (convention "always-on")?
 * -> startDate == null && endDate == null → "Dịch vụ luôn sẵn sàng".
 *    FE filter upcoming/past bằng so sánh với now(), null = always visible.
 *    Tránh thêm column boolean isEvergreen gây redundant state.
 */
@Entity
@Table(name = "complex_events")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ComplexEvent extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, columnDefinition = "NVARCHAR(255)")
    private String title;                    // "TIỆC SINH NHẬT TRONG MƠ", "Sports Day 2026"

    /** Badge ngắn hiển thị trên card, VD: "Cùng Chúc Mừng", "Sắp Diễn Ra". */
    @Column(length = 100, columnDefinition = "NVARCHAR(100)")
    private String tag;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String description;

    @Column(name = "cover_image", columnDefinition = "NVARCHAR(MAX)")
    private String coverImage;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gallery", columnDefinition = "NVARCHAR(MAX)")
    @Builder.Default
    private List<String> gallery = new ArrayList<>();

    /** Null = dịch vụ always-on. */
    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    /** VD: "Engagement Zone". Không FK tới ComplexZone để tránh ràng buộc cứng (FE hiển thị text). */
    @Column(length = 100, columnDefinition = "NVARCHAR(100)")
    private String location;

    /** Text button CTA — Complex admin tự customize, VD: "Liên hệ đặt tiệc". */
    @Column(name = "cta_text", length = 100, columnDefinition = "NVARCHAR(100)")
    private String ctaText;

    /** Hotline liên hệ riêng cho event. Nếu null → FE fallback Partner.phone. */
    @Column(name = "cta_phone", length = 50)
    private String ctaPhone;

    @Column(name = "is_published", nullable = false)
    @Builder.Default
    private Boolean isPublished = true;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
