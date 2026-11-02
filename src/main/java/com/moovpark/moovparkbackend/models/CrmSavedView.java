package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/** Bộ lọc danh sách khách mà một người dùng lưu lại để dùng lại. {@code filters} là JSON của {@code SavedFilter}. */
@Entity
@Table(name = "crm_saved_views")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmSavedView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Nationalized
    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String filters;

    /** Cả đội xem và dùng được; chỉ người tạo sửa/xoá. */
    @Column(nullable = false)
    @Builder.Default
    private boolean shared = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
