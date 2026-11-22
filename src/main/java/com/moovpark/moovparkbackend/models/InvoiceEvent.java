package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Append-only before/after row for an invoice cancel, VAT approve/reissue or email send (TC-E-03). */
@Entity
@Table(name = "invoice_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_id", nullable = false)
    private Integer invoiceId;

    /** CANCEL | VAT_APPROVE | VAT_REISSUE | EMAIL_SENT */
    @Column(nullable = false, length = 30)
    private String action;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(length = 500)
    private String reason;

    @Column(name = "before_state", length = 200)
    private String beforeState;

    @Column(name = "after_state", length = 200)
    private String afterState;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
