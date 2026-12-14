package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/** Nội dung landing SEO ghi đè template mặc định (talent_seo_landings, V212). path = vd "/viec-lam-giao-vien-tieng-anh". */
@Entity
@Table(name = "talent_seo_landings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentSeoLanding {

    @Id
    @Column(length = 200)
    private String path;

    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> titleI18n;

    @Column(name = "h1_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> h1I18n;

    @Column(name = "meta_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> metaI18n;

    @Column(name = "intro_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> introI18n;

    @Column(nullable = false)
    @Builder.Default
    private boolean noindex = false;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}
