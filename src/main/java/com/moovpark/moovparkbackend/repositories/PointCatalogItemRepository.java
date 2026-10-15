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

    boolean existsByRootPartnerIdAndSkuAndIdNot(Integer rootPartnerId, String sku, Integer id);
    boolean existsByRootPartnerIdAndBarcodeAndIdNot(Integer rootPartnerId, String barcode, Integer id);

    /** Bản dịch tự động của tên (TranslationListener, §7.16). */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("UPDATE PointCatalogItem x SET x.nameI18n = :i18n WHERE x.id = :id")
    int updateNameI18n(@org.springframework.data.repository.query.Param("id") Integer id,
               @org.springframework.data.repository.query.Param("i18n") java.util.Map<String, String> i18n);
}
