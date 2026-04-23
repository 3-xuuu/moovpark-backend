package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tenant_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantSetting extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(columnDefinition = "NVARCHAR(255)")
    private String slogan;

    @Column(name = "primary_color", length = 7)
    private String primaryColor;

    @Column(name = "facebook_url", length = 255)
    private String facebookUrl;

    @Column(name = "instagram_url", length = 255)
    private String instagramUrl;

    @Column(name = "youtube_url", length = 255)
    private String youtubeUrl;

    @Column(name = "font_family", length = 100)
    private String fontFamily;

    @Column(name = "border_radius", length = 50)
    private String borderRadius;

    @Column(name = "header_color", length = 20)
    private String headerColor;

    @Column(name = "footer_color", length = 20)
    private String footerColor;

    @Column(name = "section_color", length = 20)
    private String sectionColor;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
