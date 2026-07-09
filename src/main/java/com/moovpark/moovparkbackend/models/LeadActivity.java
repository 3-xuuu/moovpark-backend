package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CallOutcome;
import com.moovpark.moovparkbackend.models.enums.LeadActivityType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * Nhật ký chăm sóc lead — mỗi cuộc gọi, tin Zalo, buổi gặp, ghi chú tư vấn.
 *
 * <p>WHY tách khỏi {@link LeadStageEvent}: stage event chỉ sinh ra khi lead ĐỔI
 * giai đoạn. Một SALES gọi 5 lần trong lúc lead vẫn đứng ở CONSULTED thì không có
 * event nào — nên {@code activityCount} tính từ stage event là con số vô nghĩa
 * (nó đo số lần kéo thẻ, không đo công sức). Bảng này mới là nguồn thật của
 * "staff đã làm gì", và cũng là nguồn tính response-time.</p>
 *
 * <p>Append-only. Xoá theo lead (ON DELETE CASCADE).</p>
 */
@Entity
@Table(name = "lead_activities")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeadActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "lead_id", nullable = false)
    private Integer leadId;

    /** Staff thực hiện. NULL cho sự kiện hệ thống (hiện chưa có, để ngỏ). */
    @Column(name = "actor_staff_id")
    private Integer actorStaffId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LeadActivityType type;

    /** Chỉ dùng cho CALL / MEETING. */
    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private CallOutcome outcome;

    /** Nội dung tư vấn / tóm tắt cuộc gọi. */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String content;

    /** Thời lượng cuộc gọi (giây). NULL nếu không đo. */
    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    /**
     * Thời điểm việc THỰC SỰ xảy ra — tách khỏi {@code createdAt} để SALES ghi bù
     * cuộc gọi hôm qua mà KPI response-time vẫn đúng mốc thật.
     */
    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.occurredAt == null) {
            this.occurredAt = this.createdAt;
        }
    }
}
