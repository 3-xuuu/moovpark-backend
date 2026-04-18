package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * ComplexSignatureProgram — chương trình đặc trưng (signature) của 1 Complex.
 * Ví dụ: Moov Sports, Moov S.T.E.A.M, Moov Gym, Moov English.
 *
 * WHY tách khỏi AcademicProgram?
 * -> AcademicProgram (programs table) là khung academic có cấu trúc
 *    (Program → Course → Lesson → Class), được Course FK tới.
 *    SignatureProgram là showcase marketing (có themeColor, gallery, shortDesc)
 *    — lifecycle và query pattern hoàn toàn khác. Gộp chung sẽ pollute schema
 *    academic bằng các field marketing không liên quan.
 *
 * WHY JSONB cho gallery thay vì bảng riêng?
 * -> Gallery là list string ngắn (5-10 ảnh), lifecycle gắn chặt program,
 *    không ai query ảnh độc lập. JSONB = loại bỏ JOIN không cần thiết,
 *    khớp pattern đã dùng cho Partner.bankAccounts, passConfigs.
 */
@Entity
@Table(name = "complex_signature_programs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ComplexSignatureProgram extends BaseEntity {

    /** FK tới Partner(type=COMPLEX). WHY Integer raw: đồng bộ convention với ComplexZone. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, columnDefinition = "NVARCHAR(255)")
    private String name;                     // "Moov Sports"

    @Column(name = "short_desc", columnDefinition = "NVARCHAR(MAX)")
    private String shortDesc;                // Tagline ngắn hiển thị trên card

    @Column(length = 50)
    private String icon;                     // Lucide icon name: "Activity", "Globe"...

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String image;                    // Ảnh chính hiển thị trên card

    /**
     * WHY themeColor là String (token) thay vì hex?
     * -> FE map token → Tailwind class cho UI consistency.
     *    Token hợp lệ: "orange" | "blue" | "sky" | "pale".
     *    Nếu lưu hex, mỗi Complex có thể nhập màu lệch brand → khó kiểm soát.
     */
    @Column(name = "theme_color", length = 20)
    private String themeColor;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "is_published", nullable = false)
    @Builder.Default
    private Boolean isPublished = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gallery", columnDefinition = "NVARCHAR(MAX)")
    @Builder.Default
    private List<String> gallery = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
