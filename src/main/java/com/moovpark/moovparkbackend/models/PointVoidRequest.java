package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointVoidRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Yêu cầu huỷ đơn điểm quá 15 phút (V81). Duyệt thì {@code PointRedemptionService.voidOrderApproved} hoàn điểm + kho. */
@Entity
@Table(name = "point_void_requests")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class PointVoidRequest extends BaseEntity {
    @Column(name = "root_partner_id", nullable = false) private Integer rootPartnerId;
    @Column(name = "order_id", nullable = false) private Integer orderId;
    @Column(name = "seller_node_id", nullable = false) private Integer sellerNodeId;
    @Column(name = "requested_by_user_id", nullable = false) private Integer requestedByUserId;
    @Column(name = "reason", nullable = false, length = 300) private String reason;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10) private PointVoidRequestStatus status;
    @Column(name = "decided_by_user_id") private Integer decidedByUserId;
    @Column(name = "decided_at") private LocalDateTime decidedAt;
    @Column(name = "decision_note", length = 300) private String decisionNote;
}
