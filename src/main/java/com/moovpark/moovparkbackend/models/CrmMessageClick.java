package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một lượt bấm link trong thư. {@code url} đã bỏ query string và fragment. */
@Entity
@Table(name = "crm_message_clicks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmMessageClick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false)
    private Integer messageId;

    @Column(nullable = false, length = 500)
    private String url;

    @Column(name = "is_unsubscribe", nullable = false)
    private boolean unsubscribe;

    @Column(name = "clicked_at", nullable = false)
    private LocalDateTime clickedAt;
}
