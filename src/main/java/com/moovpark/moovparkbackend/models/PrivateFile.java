package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** TC-I-04: metadata behind an authenticated file proxy URL. */
@Entity
@Table(name = "private_files")
@Getter
@Setter
@NoArgsConstructor
public class PrivateFile {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID token;

    @Column(name = "object_name", nullable = false, columnDefinition = "TEXT")
    private String objectName;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "file_name", columnDefinition = "TEXT")
    private String fileName;

    @Column(name = "content_type", length = 120)
    private String contentType;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
