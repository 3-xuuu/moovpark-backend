package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GalleryImage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GalleryImageRepository extends JpaRepository<GalleryImage, Integer> {
    List<GalleryImage> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    List<GalleryImage> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /**
     * Paginated admin listing — search vao caption.
     * WHY ORDER BY displayOrder: gallery hien thi theo thu tu admin sap xep tay.
     */
    @Query("""
            SELECT g FROM GalleryImage g
            WHERE g.partnerId = :partnerId
              AND (:search = '' OR LOWER(g.caption) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY g.displayOrder ASC, g.id ASC
            """)
    Page<GalleryImage> pageByPartner(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);
}
