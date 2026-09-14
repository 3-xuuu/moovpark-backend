package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Mapping cột đã nhớ theo tenant + fingerprint header (file cùng cấu trúc → tự map). */
@Entity
@Table(name = "migration_mappings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "header_fingerprint", nullable = false, length = 64)
    private String headerFingerprint;

    @Column(name = "source_system", length = 100)
    private String sourceSystem;

    @Column(name = "mapping_json", nullable = false, columnDefinition = "TEXT")
    private String mappingJson;

    @Column(name = "last_used_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastUsedAt = LocalDateTime.now();
}
