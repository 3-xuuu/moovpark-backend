package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/** File đính kèm của Estimate. */
@Entity
@Table(name = "estimate_attachments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EstimateAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "estimate_id", nullable = false)
    private Integer estimateId;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @Column(name = "file_type")
    private String fileType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estimate_id", insertable = false, updatable = false)
    private Estimate estimate;
}
