package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "complex_zones")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplexZone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId; // ID of the Complex

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 50)
    private String type; // e.g. 'ENGAGEMENT', 'ACTIVITY'

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String description;

    @Column(length = 50)
    private String icon;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String imageUrl;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String galleryJson; // JSON array of strings
}
