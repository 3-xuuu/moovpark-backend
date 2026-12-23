package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Há»“ sÆ¡ nhÃ  Ä‘áº§u tÆ° (Investment) muá»‘n má»Ÿ nhÆ°á»£ng quyá»n MoovPark.
 * Password/HasPassword lÆ°u á»Ÿ Ä‘Ã¢y vÃ¬ Investment lÃ  guest entity (chÆ°a cÃ³ User).
 * WHY: TÃ¡ch Investment khá»i User table Ä‘á»ƒ trÃ¡nh leak thÃ´ng tin nhÃ  Ä‘áº§u tÆ°
 *      vÃ o há»‡ thá»‘ng User chÃ­nh trÆ°á»›c khi Ä‘Æ°á»£c phÃª duyá»‡t.
 */
@Entity
// Chỉ ghi cột đã đổi: đồng bộ DocuSign chờ mạng lâu, không được ghi đè địa chỉ khách vừa lưu trong lúc đó.
@org.hibernate.annotations.DynamicUpdate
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

    @Column(nullable = false, columnDefinition = "VARCHAR(100)")
    private String fullName;

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(nullable = false)
    private String password;

    @Column(name = "has_password", nullable = false)
    private String hasPassword;

    @Column(name = "proposed_location", nullable = false, columnDefinition = "VARCHAR(500)")
    private String proposedLocation;

    /* ====== LEGAL ENTITY ====== */
    @Column(name = "legal_entity_name", length = 255, columnDefinition = "VARCHAR(500)")
    private String legalEntityName;

    @Column(name = "tax_code", length = 50)
    private String taxCode;

    @Column(name = "legal_representative", length = 150, columnDefinition = "VARCHAR(500)")
    private String legalRepresentative;

    /* ====== FINANCIAL ====== */
    @Column(name = "available_capital", nullable = false, columnDefinition = "VARCHAR(500)")
    private String availableCapital;

    @Column(name = "capital_source", length = 50, columnDefinition = "VARCHAR(500)")
    private String capitalSource; // self | loan | mixed | investor

    @Column(name = "bank_confirmation_files", columnDefinition = "TEXT")
    private String bankConfirmationFiles; // JSON list file URLs

    /* ====== LOCATION ====== */
    @Column(name = "floor_area", length = 50, columnDefinition = "VARCHAR(500)")
    private String floorArea;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

    @Column(name = "premises_images", columnDefinition = "TEXT")
    private String premisesImages; // JSON list image URLs

    /* ====== DESIRED AREA ====== */
    @Column(name = "desired_areas", columnDefinition = "VARCHAR(500)")
    private String desiredAreas; // JSON list

    @Column(name = "special_requirements", columnDefinition = "VARCHAR(500)")
    private String specialRequirements;

    /** RESORT | STANDARD | FLAGSHIP — mô hình ghi vào hợp đồng, quyết định phí cấp phép. */
    @Column(name = "center_model", length = 16)
    private String centerModel;

    /* ====== WORKFLOW ====== */
    // WHY: String tráº¡ng thÃ¡i thay vÃ¬ enum Ä‘á»ƒ admin cÃ³ thá»ƒ thÃªm stage má»›i mÃ  khÃ´ng cáº§n migration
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

    /* ====== PRODUCT LINE (portal hai nhánh) ====== */
    @Column(name = "product_line", length = 32, nullable = false)
    @Builder.Default
    private String productLine = "MOOVPARK_LICENSING"; // MOOVPARK_LICENSING | MOOVOS_FRANCHISE

    @Column(name = "premises_status", length = 24)
    private String premisesStatus; // HAS_SITE | SEEKING_SITE — chỉ dùng cho nhánh Licensing

    /* ====== FRANCHISE BUSINESS PROFILE (Trang 4, chỉ MOOVOS_FRANCHISE) ====== */
    @Column(name = "business_license_no", length = 64)
    private String businessLicenseNo;

    /** STK investor — PII tài chính, mã hoá at rest; không có query tra cứu. */
    @Column(name = "bank_account_info", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankAccountInfo;

    @Column(name = "active_branch_count")
    private Integer activeBranchCount;

    @Column(name = "training_programs", columnDefinition = "TEXT")
    private String trainingPrograms; // JSON: string[]

    @Column(name = "expansion_roadmap", columnDefinition = "TEXT")
    private String expansionRoadmap; // JSON: [{year, targetBranches, market}]

    /* ====== ADMIN: KHỞI TẠO TRUNG TÂM (mục 7.2) ====== */
    @Column(name = "partner_id")
    private Integer partnerId; // NULL = chưa khởi tạo tenant thật

    @Column(name = "initialized_at")
    private LocalDateTime initializedAt;

    @Column(name = "success_manager_id")
    private Long successManagerId;

    /** Sales phụ trách deal này — NULL = chưa gán, dùng đội chung. Chưa có role
     *  SYSTEM_SALES (task riêng); cột này chỉ để PortalRecipientResolver có sẵn
     *  chỗ ưu tiên khi role đó ra đời, không đụng lại 10 điểm gửi mail. */
    @Column(name = "assigned_sales_id")
    private Long assignedSalesId;

    /** ISO-2, thu lúc đăng ký — nuôi auto-gán sales theo lãnh thổ (SalesAssignmentService). */
    @Column(name = "country", length = 2)
    private String country;

    /**
     * Snapshot mã giới thiệu affiliate nhập lúc đăng ký portal (Luồng 2). Chỉ để
     * AdminInvestmentController#initializeCenter tự resolve lại attribution khi
     * tạo Partner thật — xem AffiliateService.attribute().
     */
    @Column(name = "referral_code", length = 12)
    private String referralCode;

    /* ====== DUYỆT TÀI CHÍNH (accountant) — chặn trước bước admin/sales duyệt ====== */
    @Column(name = "finance_status", length = 16, nullable = false)
    @Builder.Default
    private String financeStatus = "PENDING"; // PENDING | APPROVED | REJECTED

    @Column(name = "finance_reviewed_by")
    private Long financeReviewedBy;

    @Column(name = "finance_reviewed_at")
    private LocalDateTime financeReviewedAt;

    @Column(name = "finance_review_note", columnDefinition = "TEXT")
    private String financeReviewNote;

    /* ====== THÔNG TIN IN VÀO HỢP ĐỒNG ====== */
    /** Trụ sở của bên nhận. Khác {@link #address}, là địa chỉ mặt bằng đề xuất. */
    @Column(name = "registered_address", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String registeredAddress;

    /** Địa điểm trung tâm đã chốt; trống thì dùng địa chỉ mặt bằng khi khách đã có mặt bằng. */
    @Column(name = "center_address", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String centerAddress;

    /** JSON các giá trị đã in vào bản đem ký. Null = chưa có bản nào được đem ký với nội dung đã điền. */
    @Column(name = "contract_terms", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String contractTerms;

    /** Dấu vân tay của bản hợp đồng khách đã xác nhận đọc. */
    @Column(name = "contract_read_version", length = 64)
    private String contractReadVersion;

    /* ====== KÝ/ĐÓNG DẤU PHÍA MOOVPARK (countersign) ====== */
    @Column(name = "countersigned_by")
    private Long countersignedBy;

    @Column(name = "countersigned_at")
    private LocalDateTime countersignedAt;

    @Column(name = "countersign_seal_url", length = 500)
    private String countersignSealUrl;

    /* ====== DOCUSIGN ENVELOPE (optional; internal e-sign remains the fallback) ====== */
    @Column(name = "docusign_envelope_id", length = 64)
    private String docusignEnvelopeId;

    @Column(name = "docusign_status", length = 32)
    private String docusignStatus;

    @Column(name = "docusign_sent_at")
    private LocalDateTime docusignSentAt;

    @Column(name = "docusign_investor_signed_at")
    private LocalDateTime docusignInvestorSignedAt;

    @Column(name = "docusign_completed_at")
    private LocalDateTime docusignCompletedAt;

    @Column(name = "docusign_document_url", length = 500)
    private String docusignDocumentUrl;

    @Column(name = "docusign_certificate_url", length = 500)
    private String docusignCertificateUrl;

    // --- Relationships ---

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<InvestmentJourney> journeys = new ArrayList<>();

    @OneToMany(mappedBy = "investment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<InvestmentDocumentAcceptance> documentAcceptances = new ArrayList<>();

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }

}
