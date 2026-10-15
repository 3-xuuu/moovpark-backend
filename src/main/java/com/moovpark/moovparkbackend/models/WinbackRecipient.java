package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một phụ huynh đã nhận tin của một chiến dịch mời quay lại (V74), kèm dấu vết học viên có vào lớp lại sau đó không. */
@Entity
@Table(name = "winback_recipients")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WinbackRecipient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "campaign_id", nullable = false)
    private Integer campaignId;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "sent_at", nullable = false)
    @Builder.Default
    private LocalDateTime sentAt = LocalDateTime.now();

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    @Column(name = "returned_registration_id")
    private Integer returnedRegistrationId;
}
