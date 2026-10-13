package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Phụ huynh đã xem một bản phát hành của học bạ kỳ (V57). Mỗi (phiếu, bản, phụ huynh) tối đa một dòng. */
@Entity
@Table(name = "report_acknowledgements")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportAcknowledgement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "report_id", nullable = false)
    private Integer reportId;

    @Column(name = "revision_no", nullable = false)
    private Integer revisionNo;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(name = "acknowledged_at", nullable = false)
    @Builder.Default
    private LocalDateTime acknowledgedAt = LocalDateTime.now();
}
