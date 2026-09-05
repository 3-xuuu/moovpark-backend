package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** File tenant tải qua /api/upload; dùng làm sổ dung lượng cho quota theo gói. */
@Entity
@Table(name = "tenant_storage_objects",
        uniqueConstraints = @UniqueConstraint(name = "uq_tenant_storage_file_url", columnNames = "file_url"),
        indexes = @Index(name = "idx_tenant_storage_root", columnList = "root_tenant_id"))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TenantStorageObject extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "file_url", nullable = false, length = 1000)
    private String fileUrl;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes;

    @Column(name = "upload_kind", nullable = false, length = 30)
    private String uploadKind;
}
