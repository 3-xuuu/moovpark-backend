package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** Chi tiết của một Report — mỗi item tương ứng với một ReportTemplate. */
@Entity
@Table(name = "report_details")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "report_id")
    private Integer reportId;

    @Column(name = "template_id")
    private Integer templateId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", insertable = false, updatable = false)
    private Report report;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", insertable = false, updatable = false)
    private ReportTemplate template;
}
