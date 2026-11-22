package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Banner quảng cáo tuyển dụng ở hero talent.moovpark.com (V187). Admin MoovPark tạo; hiện công khai khi {@link #active}
 * và đang trong khung {@code [startsAt, endsAt)} (null = không giới hạn phía đó).
 */
@Entity
@Table(name = "talent_banners")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentBanner extends BaseEntity {

    public enum LinkType { JOB, CENTER, EXTERNAL }

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "link_type", nullable = false, length = 10)
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private LinkType linkType;

    @Column(name = "link_target", nullable = false, length = 500)
    private String linkTarget;

    @Column(name = "advertiser_partner_id")
    private Integer advertiserPartnerId;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;

    @Column(name = "sort_order", nullable = false)
    @lombok.Builder.Default
    private Integer sortOrder = 0;

    @Column(nullable = false)
    @lombok.Builder.Default
    private Boolean active = true;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    /** Đang được hiện công khai tại thời điểm {@code now}. */
    public boolean isLiveAt(LocalDateTime now) {
        return Boolean.TRUE.equals(active)
                && (startsAt == null || !startsAt.isAfter(now))
                && (endsAt == null || endsAt.isAfter(now));
    }
}
