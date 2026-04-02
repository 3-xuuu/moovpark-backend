package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/**
 * Lịch sử quét thẻ MoovPass (MoovPassScanLog).
 * 
 * WHY: Triệt tiêu Center & PartnerMoovPass — quy về Partner Aggregate Root.
 * Đảm bảo tính duy nhất của scan mỗi ngày theo Partner.
 */
@Entity
@Table(
    name = "moov_pass_scan_logs",
    uniqueConstraints = @UniqueConstraint(
        name = "UC_ScanLog_Key_Partner_Date",
        columnNames = {"moov_pass_key_id", "partner_id", "scanned_date"}
    )
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassScanLog extends BaseEntity {

    @Column(name = "moov_pass_key_id", nullable = false)
    private Integer moovPassKeyId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    // WHY: scanned_date tách riêng để phục vụ index/unique constraint
    @Column(name = "scanned_date", nullable = false)
    private LocalDate scannedDate;

    // --- Relationships (Lazy) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moov_pass_key_id", insertable = false, updatable = false)
    private MoovPassKey moovPassKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id", insertable = false, updatable = false)
    private Staff staff;
}
