package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "portal_roi_assumption_sets")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PortalRoiAssumptionSet {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "product_line", nullable = false, length = 32)
    private String productLine;
    @Column(name = "model_key", nullable = false, length = 20)
    private String modelKey;
    @Column(nullable = false, length = 2)
    private String country;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false)
    private Integer version;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "config_json", nullable = false, columnDefinition = "TEXT")
    private String configJson;
    @Column(name = "approved_by", length = 150)
    private String approvedBy;
    @Column(name = "approved_at")
    private LocalDateTime approvedAt;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
