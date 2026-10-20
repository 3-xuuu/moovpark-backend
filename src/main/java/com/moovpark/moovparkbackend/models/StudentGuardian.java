package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Người giám hộ PHỤ của học viên (A9-02/C5). Người giám hộ chính vẫn là {@code Student.parentId} (đủ quyền); mỗi dòng ở đây là một tài
 * khoản phụ huynh khác của cùng học viên với quyền riêng: xem, nhận thông báo, đóng tiền, đón. {@code restricted} là hạn chế pháp lý —
 * tắt mọi quyền bất kể các cờ còn lại.
 */
@Entity
@Table(name = "student_guardians")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentGuardian {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(nullable = false, length = 40)
    private String relationship;

    @Column(name = "can_view", nullable = false)
    @Builder.Default
    private boolean canView = true;

    @Column(name = "can_receive_notices", nullable = false)
    @Builder.Default
    private boolean canReceiveNotices = true;

    @Column(name = "can_pay", nullable = false)
    private boolean canPay;

    @Column(name = "can_pickup", nullable = false)
    private boolean canPickup;

    @Column(nullable = false)
    private boolean restricted;

    @Column(name = "restriction_note", length = 500)
    private String restrictionNote;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
