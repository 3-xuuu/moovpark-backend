package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.util.ArrayList;
import java.util.List;


@Entity
@Table(name = "programs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademicProgram extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Nationalized
    private String name;

    /** I18n cache cho name. */
    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> nameI18n;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** I18n cache cho description. */
    @Column(name = "description_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> descriptionI18n;

    @Column(name = "image_url")
    private String imageUrl;

    // --- Relationships ---

    /**
     * FALSE = an khoi trang public. Khong dong toi quyen xem trong admin.
     *
     * <p>WHY can cot nay? Truy van public truoc day khong loc gi — moi chuong trinh vua tao,
     * ke ca ban dang soan do, len web ngay lap tuc va center khong co cach nao an di.</p>
     */
    @Column(name = "is_visible", nullable = false)
    @Builder.Default
    private boolean isVisible = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "program", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Course> courses = new ArrayList<>();
}
