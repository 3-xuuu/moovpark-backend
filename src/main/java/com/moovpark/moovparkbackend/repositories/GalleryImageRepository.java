package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GalleryImage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface GalleryImageRepository extends JpaRepository<GalleryImage, Integer> {
    @Modifying(clearAutomatically = true)
    @Query("UPDATE GalleryImage g SET g.captionI18n = :i18n WHERE g.id = :id")
    int updateCaptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE GalleryImage g SET g.altI18n = :i18n WHERE g.id = :id")
    int updateAltI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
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
