package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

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

    /** I18n cache cho title — JSON {"en":"...","zh":"...",...}. Source = field {@code title}. */
    @Column(name = "title_i18n", columnDefinition = "NVARCHAR(MAX)")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    @Nationalized
    private String description;

    /** I18n cache cho description. */
    @Column(name = "description_i18n", columnDefinition = "NVARCHAR(MAX)")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> descriptionI18n;

    @Column(name = "cover_image")
    private String coverImage;

    @Nationalized
    private String tag; // e.g. "Summer Camp", "Workshop"

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Nationalized
    private String location;

    @Nationalized
    @Column(name = "cta_text")
    private String ctaText;

    /** I18n cache cho ctaText — button label ngan, dich rieng de quality control. */
    @Column(name = "cta_text_i18n", columnDefinition = "NVARCHAR(MAX)")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> ctaTextI18n;

    @Column(name = "cta_phone")
    private String ctaPhone;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    /**
     * So nguoi toi da co the dang ky event nay.
     *
     * WHY nullable?
     *   → null = khong gioi han (vd open house, free event). Cung pattern voi
     *     ClassEntity.capacity → consistency trong domain.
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

    // ──────────────────── Domain Behavior ────────────────────

    /**
     * WHY: Capacity check la business rule — thuoc ve entity, khong phai service.
     * Mirror pattern cua ClassEntity.hasCapacity().
     */
    public boolean hasCapacity() {
        if (capacity == null) return true;
        int current = currentBookings == null ? 0 : currentBookings;
        return current < capacity;
    }

    /** True khi event da dat capacity → frontend disable CTA. */
    public boolean isFull() {
        return !hasCapacity();
    }
}
