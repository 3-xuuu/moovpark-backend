package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Parent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParentRepository extends JpaRepository<Parent, Integer> {

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId (JWT Identity).
    Optional<Parent> findByUserId(Integer userId);

    @EntityGraph(attributePaths = {"partner"})
    Optional<Parent> findWithPartnerByUserId(Integer userId);

    Optional<Parent> findByEmail(String email);

    @org.springframework.data.jpa.repository.Query("SELECT p FROM Parent p WHERE p.partnerId = :partnerId OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId)")
    List<Parent> findByPartnerId(@org.springframework.data.repository.query.Param("partnerId") Integer partnerId);

    List<Parent> findByPartnerIdAndIdIn(Integer partnerId, List<Integer> parentIds);

    /**
     * Search phu huynh trong tenant (root + zone con) theo ten/phone/email, GIOI HAN top-N.
     *
     * WHY tach khoi findByPartnerId (load het)?
     *   -> Dropdown chon phu huynh khi tenant co hang nghin PH se nang neu load het.
     *      Typeahead: chi keo top-N khop tu khoa (Pageable = limit). Cung scope OR
     *      (tenant + zone con) nhu findByPartnerId de khong lech quyen.
     */
    @Query("""
            SELECT p FROM Parent p
            WHERE (p.partnerId = :partnerId
                   OR p.partnerId IN (SELECT sub.id FROM Partner sub WHERE sub.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:phoneHash <> '' AND p.phoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND p.phoneTail LIKE CONCAT('%', :phoneTail)) OR
                   LOWER(p.email)    LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY p.fullName ASC
            """)
    List<Parent> searchByPartnerId(@Param("partnerId") Integer partnerId,
                                   @Param("search") String search,
                                   @Param("phoneHash") String phoneHash,
                                   @Param("phoneTail") String phoneTail,
                                   Pageable pageable);
}
