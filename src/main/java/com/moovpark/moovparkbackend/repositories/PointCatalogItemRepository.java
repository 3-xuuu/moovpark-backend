package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointCatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointCatalogItemRepository extends JpaRepository<PointCatalogItem, Integer> {

    List<PointCatalogItem> findByRootPartnerIdOrderBySortOrderAscIdAsc(Integer rootPartnerId);

    List<PointCatalogItem> findByRootPartnerIdAndSellerNodeIdOrderBySortOrderAscIdAsc(
            Integer rootPartnerId, Integer sellerNodeId);
}
