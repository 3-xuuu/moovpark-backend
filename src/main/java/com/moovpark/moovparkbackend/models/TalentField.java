package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;

import java.util.Map;

/**
 * Danh mục ngành / môn của tin tuyển dụng Talent (bảng talent_fields, V212). Admin sửa được.
 * {@code code} giữ trùng mã TutorSubject cho các môn gia sư để gia sư, lớp phụ huynh và tin dùng chung một bộ mã.
 */
@Entity
@Table(name = "talent_fields")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentField {

    @Id
    @Column(length = 40)
    private String code;

    /** Slug URL landing (/viec-lam-{slug}); cố định sau khi tạo để không gãy link SEO. */
    @Column(nullable = false, unique = true, length = 60)
    private String slug;

    @Column(name = "group_code", nullable = false, length = 30)
    private String groupCode;

    @Column(name = "name_i18n", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> nameI18n;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    public String resolveName(String lang) {
        if (nameI18n != null && lang != null && nameI18n.containsKey(lang)) return nameI18n.get(lang);
        if (nameI18n != null && nameI18n.containsKey("en")) return nameI18n.get("en");
        return code;
    }
}
