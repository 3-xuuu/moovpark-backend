package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Thông báo hệ thống (Notification) gửi đến Teacher hoặc Parent. */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id")
    private Integer partnerId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    private String url;

    // "teacher" | "parent" — xác định đối tượng nhận thông báo
    private String type;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
