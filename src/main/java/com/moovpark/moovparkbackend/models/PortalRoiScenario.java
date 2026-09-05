package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "portal_roi_scenarios")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PortalRoiScenario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;
    @Column(name = "assumption_set_id", nullable = false)
    private Long assumptionSetId;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(nullable = false, length = 16)
    private String outlook;
    @Column(name = "input_json", nullable = false, columnDefinition = "TEXT")
    private String inputJson;
    @Column(name = "result_json", nullable = false, columnDefinition = "TEXT")
    private String resultJson;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
