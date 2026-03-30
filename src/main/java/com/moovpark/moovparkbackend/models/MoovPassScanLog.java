package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lịch sử quét thẻ MoovPass (MoovPassScanLog).
 * Unique constraint trên (moov_pass_key_id, center_id, scanned_date) đảm bảo
 * mỗi thẻ chỉ được quét một lần mỗi ngày tại một trung tâm.
 */
@Entity
@Table(
    name = "moov_pass_scan_logs",
    uniqueConstraints = @UniqueConstraint(
        name = "UC_ScanLog_Key_Center_Date",
        columnNames = {"moov_pass_key_id", "center_id", "scanned_date"}
    )
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassScanLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer scanLogId;

    @Column(name = "center_id", nullable = false)
    private Integer centerId;

    @Column(name = "moov_pass_key_id", nullable = false)
    private Integer moovPassKeyId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "partner_moov_pass_id")
    private Integer partnerMoovPassId;

    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    @Column(name = "scanned_at", nullable = false)
    private LocalDateTime scannedAt;

    // WHY: scannedDate tách riêng khỏi scannedAt để phục vụ unique constraint và query theo ngày
    @Column(name = "scanned_date", nullable = false)
    private LocalDate scannedDate;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "center_id", insertable = false, updatable = false)
    private Center center;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moov_pass_key_id", insertable = false, updatable = false)
    private MoovPassKey moovPassKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_moov_pass_id", insertable = false, updatable = false)
    private PartnerMoovPass partnerMoovPass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id", insertable = false, updatable = false)
    private Staff staff;
}
