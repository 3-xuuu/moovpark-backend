package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Phiên bản hợp đồng (mục 5.3 kế hoạch portal) — admin upload bản mới, portal xem lịch sử. */
@Entity
@Table(name = "portal_document_versions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PortalDocumentVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    @Column(name = "document_type", nullable = false, length = 32)
    private String documentType;

    @Column(name = "version_no", nullable = false)
    private int versionNo;

    @Column(name = "file_url", nullable = false, columnDefinition = "TEXT")
    private String fileUrl;

    @Column(name = "uploaded_by", nullable = false, length = 16)
    @Builder.Default
    private String uploadedBy = "MOOV";

    @Column(name = "change_note", columnDefinition = "TEXT")
    private String changeNote;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
