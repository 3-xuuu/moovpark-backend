package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** Một điểm Moov Park Center trong khu vực của Master. */
@Entity
@Table(name = "master_locations")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class MasterLocation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "master_id", nullable = false)
    private Long masterId;
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "province_number", nullable = false)
    private Integer provinceNumber;
    @Column(name = "opened_on", nullable = false)
    private LocalDate openedOn;
    @Column(name = "license_fee_amount")
    private Long licenseFeeAmount;
    @Column(name = "license_fee_currency", length = 10)
    private String licenseFeeCurrency;
    @Column(name = "license_fee_collected_on")
    private LocalDate licenseFeeCollectedOn;
}
