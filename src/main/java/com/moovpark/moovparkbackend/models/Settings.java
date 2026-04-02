package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Settings — Cấu hình hệ thống dạng key-value.
 */
@Entity
@Table(name = "settings")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Settings extends BaseEntity {

    private String title;

    @Column(columnDefinition = "TEXT")
    private String value;

    @Column(name = "is_actived")
    private Boolean isActived;
}
