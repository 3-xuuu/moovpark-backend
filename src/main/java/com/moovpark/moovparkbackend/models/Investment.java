package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Hồ sơ nhà đầu tư (Investment) muốn mở nhượng quyền MoovPark.
 * Password/HasPassword lưu ở đây vì Investment là guest entity (chưa có User).
 * WHY: Tách Investment khỏi User table để tránh leak thông tin nhà đầu tư
 *      vào hệ thống User chính trước khi được phê duyệt.
 */
@Entity
@Table(name = "investments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Investment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, columnDefinition = "NVARCHAR(100)")
    private String fullName;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String password;

    @Column(name = "has_password", nullable = false)
    private String hasPassword;

    @Column(name = "proposed_location", nullable = false, columnDefinition = "NVARCHAR(500)")
    private String proposedLocation;

    /* ====== LEGAL ENTITY ====== */
    @Column(name = "legal_entity_name", length = 255, columnDefinition = "NVARCHAR(500)")
    private String legalEntityName;

    @Column(name = "tax_code", length = 50)
    private String taxCode;

    @Column(name = "legal_representative", length = 150, columnDefinition = "NVARCHAR(500)")
    private String legalRepresentative;

    /* ====== FINANCIAL ====== */
    @Column(name = "available_capital", nullable = false, columnDefinition = "NVARCHAR(500)")
    private String availableCapital;

    @Column(name = "capital_source", length = 50, columnDefinition = "NVARCHAR(500)")
    private String capitalSource; // self | loan | mixed | investor

    @Column(name = "bank_confirmation_files", columnDefinition = "TEXT")
    private String bankConfirmationFiles; // JSON list file URLs

    /* ====== LOCATION ====== */
    @Column(name = "floor_area", length = 50, columnDefinition = "NVARCHAR(500)")
    private String floorArea;

    @Column(length = 500, columnDefinition = "NVARCHAR(500)")
    private String address;

    @Column(name = "premises_images", columnDefinition = "TEXT")
    private String premisesImages; // JSON list image URLs

    /* ====== DESIRED AREA ====== */
    @Column(name = "desired_areas", columnDefinition = "NVARCHAR(500)")
    private String desiredAreas; // JSON list

    @Column(name = "special_requirements", columnDefinition = "NVARCHAR(500)")
    private String specialRequirements;

    /* ====== WORKFLOW ====== */
    // WHY: String trạng thái thay vì enum để admin có thể thêm stage mới mà không cần migration
    @Column(length = 50, nullable = false)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT | SUBMITTED | VERIFIED | REJECTED

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    /* ====== PROGRESS ====== */
    @Column(name = "current_stage")
    @Builder.Default
    private int currentStage = 1;

    @Column(name = "is_journey_completed")
    @Builder.Default
    private boolean isJourneyCompleted = false;

    // --- Relationships ---

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<InvestmentJourney> journeys = new ArrayList<>();

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<InvestmentDocumentAcceptance> documentAcceptances = new ArrayList<>();
}
