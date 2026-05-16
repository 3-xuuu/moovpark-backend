package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Banner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * BannerRepository — Banner CRUD scoped theo tenant (V20260516).
 *
 * <p>WHY pattern {@code partnerId = :pid OR partner.parentId = :pid} cho tat
 * ca query list/count:
 *   Sau V20260514 banner anchor o root tenant (Complex/Center), nhung
 *   data cu co the van co partner_id = zone.id (created truoc migration).
 *   Mobile app_family gio gui partnerId = rootTenantId → can match ca:
 *     - banner.partnerId = rootTenantId (root truc tiep, post-refactor).
 *     - banner.partner.parentId = rootTenantId (zone leaf, legacy).
 *   Cung pattern voi CourseRepository, ClassRepository, ClassScheduleRepository.
 * </p>
 *
 * <p>WHY giu nguyen findByIdAndPartnerId (1-record lookup): khi web admin
 * thao tac single banner (GET/UPDATE/DELETE by id) thi luon truyen partnerId
 * tu URL path /api/partners/{partnerId}/banners — value do la rootTenantId
 * cua phien quan tri. Strict equality OK.</p>
 */
@Repository
public interface BannerRepository extends JpaRepository<Banner, Integer> {

    @Query("SELECT b FROM Banner b WHERE b.partnerId = :partnerId OR b.partner.parentId = :partnerId")
    List<Banner> findByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("SELECT b FROM Banner b WHERE (b.partnerId = :partnerId OR b.partner.parentId = :partnerId) AND b.isActive = true")
    List<Banner> findByPartnerIdAndIsActiveTrue(@Param("partnerId") Integer partnerId);

    Optional<Banner> findByIdAndPartnerId(Integer id, Integer partnerId);

    @Query("SELECT COUNT(b) FROM Banner b WHERE (b.partnerId = :partnerId OR b.partner.parentId = :partnerId) AND b.isActive = true")
    long countByPartnerIdAndIsActiveTrue(@Param("partnerId") Integer partnerId);
}
