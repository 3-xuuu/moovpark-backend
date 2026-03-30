package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.Gender;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Học viên (Student) — được gán vào nhiều lớp thông qua StudentClass (many-to-many).
 * DescriptionJson lưu thông tin bổ sung dynamic của từng học sinh theo định dạng JSON.
 */
@Entity
@Table(name = "students")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "full_name")
    private String fullName;

    // WHY: ORDINAL bị loại bỏ → dùng STRING để tránh bug khi thêm/đổi thứ tự enum
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Gender gender = Gender.MALE;

    private String cccd;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    private String status;

    // WHY: JSON được lưu dưới dạng TEXT để hỗ trợ dynamic field của từng Partner
    @Column(name = "description_json", columnDefinition = "TEXT")
    private String descriptionJson;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
    @Builder.Default
    private List<StudentClass> studentClasses = new ArrayList<>();
}
