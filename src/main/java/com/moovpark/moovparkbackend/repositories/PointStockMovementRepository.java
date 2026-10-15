package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointStockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PointStockMovementRepository extends JpaRepository<PointStockMovement, Integer> {
    List<PointStockMovement> findTop100ByItemIdOrderByCreatedAtDescIdDesc(Integer itemId);
    boolean existsByOrderIdAndMovementType(Integer orderId,
            com.moovpark.moovparkbackend.models.enums.PointStockMovementType movementType);
}
