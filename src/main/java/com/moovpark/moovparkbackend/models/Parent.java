package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.util.ArrayList;
import java.util.List;

/**
 * Parent â€” Phá»¥ huynh thuá»™c 1 Partner.
 */
@Entity
@Table(name = "parents")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Parent extends BaseEntity {

    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "partner_id", nullable = false)
    private int partnerId;

    @Column(name = "full_name", columnDefinition = "VARCHAR(255)")
    private String fullName;

    /**
     * WHY KHÔNG mã hoá phone (khác address/cccd)?
     * -> Lễ tân tra cứu học sinh theo SĐT phụ huynh (StudentRepository/ParentRepository
     *    LIKE search) — mã hoá random-IV sẽ vô hiệu hoá tính năng này ngay lập tức.
     *    Cần thiết kế blind-index riêng mới mã hoá được cột này an toàn — chưa làm.
     */
    private String phone;
    private String email;

    /** Mã hoá at rest (AES-256-GCM) — địa chỉ không dùng cho tra cứu/search ở đâu. */
    @Nationalized
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ParentClass> parentClasses = new ArrayList<>();
}
