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

    private String phone;
    private String email;
    @Nationalized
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
