package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** Thông tin ngân hàng của Partner để nhận thanh toán. */
@Entity
@Table(name = "partner_bank_infos")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartnerBankInfo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "bank_account_number", nullable = false)
    private String bankAccountNumber;

    @Column(name = "bank_name", nullable = false)
    private String bankName;

    @Column(name = "account_holder", nullable = false)
    private String accountHolder;

    @Column(name = "qr_code_url")
    private String qrCodeUrl;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
