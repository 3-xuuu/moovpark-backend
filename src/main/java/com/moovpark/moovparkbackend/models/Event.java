package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "events")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Event extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Nationalized
    @Column(nullable = false)
    private String title;

    /** I18n cache cho title â€” JSON {"en":"...","zh":"...",...}. Source = field {@code title}. */
    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    @Nationalized
    private String description;

    /** I18n cache cho description. */
    @Column(name = "description_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> descriptionI18n;

    @Column(name = "cover_image")
    private String coverImage;

    @Nationalized
    private String tag; // e.g. "Summer Camp", "Workshop"

    @Column(name = "tag_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> tagI18n;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Nationalized
    private String location;

    @Column(name = "location_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> locationI18n;

    @Nationalized
    @Column(name = "cta_text")
    private String ctaText;

    /** I18n cache cho ctaText â€” button label ngan, dich rieng de quality control. */
    @Column(name = "cta_text_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> ctaTextI18n;

    @Column(name = "cta_phone")
    private String ctaPhone;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    /**
     * Gia ve event (per person). NULL = chua cau hinh gia (admin upsert sau);
     * 0 = mien phi co chu y. Distinguish bang null check thay vi default 0
     * de tranh nham "free" voi "chua dat gia".
     *
     * WHY per-person:
     *   â†’ Simple, khop voi most edutainment use case (workshop, mini-event).
     *     Phuc tap hon (tier adult/child) co the them sau qua bang
     *     event_price_tiers neu can.
     */
    @Column(precision = 18, scale = 2)
    private BigDecimal price;

    /**
     * So nguoi toi da co the dang ky event nay.
     *
     * WHY nullable?
     *   â†’ null = khong gioi han (vd open house, free event). Cung pattern voi
     *     ClassEntity.capacity â†’ consistency trong domain.
     */
    private Integer capacity;

    /**
     * So nguoi da dang ky hien tai. Admin update tay khi co customer goi
     * dien dang ky (Phase 1). Phase 2 se auto-increment qua EventRegistration.
     */
    @Column(name = "current_bookings")
    @Builder.Default
    private Integer currentBookings = 0;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * WHY: Capacity check la business rule â€” thuoc ve entity, khong phai service.
     * Mirror pattern cua ClassEntity.hasCapacity().
     */
    public boolean hasCapacity() {
        if (capacity == null) return true;
        int current = currentBookings == null ? 0 : currentBookings;
        return current < capacity;
    }

    /** True khi event da dat capacity â†’ frontend disable CTA. */
    public boolean isFull() {
        return !hasCapacity();
    }

    /**
     * True khi event da qua ngay {@code endDate} (tinh theo timezone Asia/Ho_Chi_Minh).
     *
     * <p><b>WHY computed (khong luu cot status)?</b><br>
     * Trang thai "expired" phu thuoc thoi gian â†’ khong can persist. Neu luu DB
     * thi can cron job update moi dem â†’ them moving parts, drift bug khi cron fail.
     * Compute on-the-fly + filter o repo level qua {@code endDate >= today} la
     * pattern chuan, index theo {@code end_date} la du nhanh.</p>
     *
     * <p><b>WHY so sanh theo LocalDate, khong phai LocalDateTime?</b><br>
     * Workshop 9-11h ngay 20/05 â†’ khach den muon 14h (qua endDate datetime nhung
     * van trong ngay) van duoc check-in. Sang 0h ngay 21/05 moi expired.
     * UX-friendly cho late arrival.</p>
     *
     * <p>Event khong co {@code endDate} (vd open house ongoing) â†’ never expired.</p>
     */
    @Transient
    public boolean isExpired() {
        if (endDate == null) return false;
        java.time.LocalDate today = java.time.LocalDateTime
                .now(java.time.ZoneOffset.UTC).plusHours(7).toLocalDate();
        return today.isAfter(endDate.toLocalDate());
    }

    /**
     * True khi event van duoc public web hien thi & cho khach dang ky.
     * = {@code isActive} (admin chua tat) AND {@code !isExpired} (chua qua ngay).
     *
     * WHY method derived rieng (khong inline)?
     *   â†’ Bao boc 2 condition vao 1 ngu nghia "co nen hien thi cho visitor". Tuong lai
     *     neu them dieu kien (vd da het ve, status DRAFT) â†’ sua 1 cho.
     */
    @Transient
    public boolean isVisible() {
        return isActive && !isExpired();
    }
}
