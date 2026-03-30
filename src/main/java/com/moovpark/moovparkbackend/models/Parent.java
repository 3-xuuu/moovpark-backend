package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Phụ huynh (Parent) — tài khoản phụ huynh học sinh, liên kết với User và Partner.
 * Parent có thể theo dõi nhiều lớp học thông qua ParentClass (many-to-many).
 */
@Entity
@Table(name = "parents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Parent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "full_name")
    private String fullName;

    private String phone;
    private String email;
    private String address;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ParentClass> parentClasses = new ArrayList<>();
}
