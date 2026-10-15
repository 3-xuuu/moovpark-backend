package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointStockMovementType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "point_stock_movements")
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class PointStockMovement extends BaseEntity {
    @Column(name = "root_partner_id", nullable = false) private Integer rootPartnerId;
    @Column(name = "seller_node_id", nullable = false) private Integer sellerNodeId;
    @Column(name = "item_id", nullable = false) private Integer itemId;
    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 20) private PointStockMovementType movementType;
    @Column(name = "qty_delta", nullable = false) private int qtyDelta;
    @Column(name = "qty_after", nullable = false) private int qtyAfter;
    @Column(name = "order_id") private Integer orderId;
    @Column(name = "user_id") private Integer userId;
    @Column(name = "note", length = 300) private String note;
}
