package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttachableType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "attachments",
        indexes = @Index(name = "idx_attachable", columnList = "attachable_type, attachable_id"))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Attachment extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "attachable_type", nullable = false)
    private AttachableType attachableType;

    @Column(name = "attachable_id", nullable = false)
    private int attachableId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_type")
    private String fileType;

    @Nationalized
    private String description;

    @Column(name = "category")
    private String category;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "language")
    private String language;
}
