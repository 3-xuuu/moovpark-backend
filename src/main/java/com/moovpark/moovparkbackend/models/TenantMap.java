package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.MapRenderMode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * TenantMap — cau hinh map cho 1 Partner (thuong la COMPLEX).
 *
 * WHY tach bang rieng thay vi nhet vao tenant_settings?
 *   -> 1) tenant_settings da phinh ~30 field branding. Map la concern khac
 *         (asset + pin layout), khong nen tron.
 *      2) Map co sub-collection (pins) -> can entity cha de @OneToMany cascade.
 *      3) Sau nay them mode SCENE_3D_AI can them aiLayoutJson, aiStatus...
 *         tach bang giu schema sach.
 *
 * WHY @OneToOne(unique partner_id) thay vi @ManyToOne?
 *   -> 1 Partner (COMPLEX) chi co 1 cau hinh map active. Service goi UPSERT
 *      theo partner_id thay vi tao record moi moi lan partner sua map.
 */
@Entity
@Table(name = "tenant_maps")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TenantMap extends BaseEntity {

    @Column(name = "partner_id", nullable = false, unique = true)
    private Integer partnerId;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Partner partner;

    /**
     * Relative URL cua anh map (vd "uploads/maps/abc.png" hoac Cloudinary URL).
     * Null khi mode = NONE hoac mode = SCENE_3D_AUTO (chua upload anh).
     */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /**
     * Kich thuoc goc cua anh upload (px).
     *
     * WHY luu o BE thay vi do o FE moi lan render?
     *   -> FE can biet aspect ratio truoc khi anh load xong (tranh CLS).
     *      Do o FE = 1 RTT phu de fetch metadata. Luu san o BE khi upload.
     */
    @Column(name = "natural_width")
    private Integer naturalWidth;

    @Column(name = "natural_height")
    private Integer naturalHeight;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 20)
    @Builder.Default
    private MapRenderMode mode = MapRenderMode.IMAGE_2D;

    /**
     * Pins gan voi map. orphanRemoval = true → khi remove khoi list,
     * Hibernate tu xoa record DB (khong can goi delete repo rieng).
     *
     * WHY cascade ALL?
     *   -> Pin lifecycle gan chat voi map: tao map → tao pin, xoa map →
     *      xoa pin (DB cung enforce qua FK ON DELETE CASCADE).
     */
    @OneToMany(mappedBy = "map", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TenantMapPin> pins = new ArrayList<>();
}
