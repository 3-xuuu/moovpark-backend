package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Bảng nối nhiều-nhiều giữa Parent và ClassEntity.
 * Cho phép phụ huynh theo dõi tiến độ của con trong nhiều lớp học.
 */
@Entity
@Table(name = "parent_classes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParentClass {

    @EmbeddedId
    private ParentClassKey id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("parentId")
    @JoinColumn(name = "parent_id")
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("classId")
    @JoinColumn(name = "class_id")
    private ClassEntity classEntity;
}
