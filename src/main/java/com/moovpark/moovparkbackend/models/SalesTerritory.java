package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Lãnh thổ sales — 1 sales (user) ôm nhiều quốc gia, 1 quốc gia có thể nhiều sales. */
@Entity
@Table(name = "sales_territories")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@IdClass(SalesTerritory.Key.class)
public class SalesTerritory {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Id
    @Column(name = "country", length = 2)
    private String country;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private Long userId;
        private String country;
    }
}
