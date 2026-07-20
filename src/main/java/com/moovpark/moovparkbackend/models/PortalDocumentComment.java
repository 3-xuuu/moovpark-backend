package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Bình luận theo điều khoản trong Deal Room MVP (mục 5.3 kế hoạch portal). */
@Entity
@Table(name = "portal_document_comments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PortalDocumentComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    @Column(name = "document_type", nullable = false, length = 32)
    private String documentType; // nda | terms | contract

    @Column(name = "clause_ref", nullable = false, length = 64)
    private String clauseRef;

    @Column(name = "anchor_text", columnDefinition = "TEXT")
    private String anchorText; // chừa sẵn cho lớp bôi đen tự do sau này

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "author_type", nullable = false, length = 16)
    @Builder.Default
    private String authorType = "PARTNER"; // PARTNER | MOOV

    @Builder.Default
    private boolean resolved = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
