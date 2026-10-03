package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PointOrderItemRepository extends JpaRepository<PointOrderItem, Integer> {

    List<PointOrderItem> findByOrderIdInOrderByIdAsc(Collection<Integer> orderIds);
}
