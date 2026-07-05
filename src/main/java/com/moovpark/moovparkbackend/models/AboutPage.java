package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Map;

/**
 * AboutPage — trang "Về chúng tôi" động của 1 tenant (singleton: 1 partner = 1 trang).
 *
 * <p>WHY entity riêng (không nhét vào TenantSetting)?
 *   → Mirror {@link FranchisePage}: trang nội dung độc lập, fetch riêng. Blocks động
 *     (tenant tự thêm/bớt) → tách khỏi branding.</p>
 *
 * <p>WHY blocks + blocks_i18n JSON (không bảng con per-block)?
 *   → Số khối động, chỉ render tuần tự, không query độc lập → JSON column tránh
 *     bảng phụ + JOIN (mirror layout_config / landing_copy_i18n). Dịch qua composite
 *     key {@code <blockId>.<field>} — TranslationListener case "about_page".</p>
 */
@Entity
@Table(name = "about_pages")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AboutPage extends BaseEntity {

    @Column(name = "partner_id", nullable = false, unique = true)
    private Integer partnerId;

    @JsonProperty("isEnabled")
    @Column(name = "is_enabled")
    @Builder.Default
    private Boolean isEnabled = false;

    /** Danh sách khối động (source theo sourceLang tenant). Thứ tự = thứ tự render. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "blocks", columnDefinition = "TEXT")
    private List<AboutBlock> blocks;

    /**
     * i18n cache — Map&lt;compositeKey, Map&lt;lang, text&gt;&gt;. compositeKey =
     * {@code <blockId>.<field>}. Fill bởi TranslationListener (Azure fanout).
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "blocks_i18n", columnDefinition = "TEXT")
    private Map<String, Map<String, String>> blocksI18n;
}
