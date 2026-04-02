package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Partner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<Partner, Integer> {

    Optional<Partner> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Partner> findByUserId(Integer userId);

    // WHY: Thay thế CenterId bằng ParentId (Hierarchy Aggregate Root).
    List<Partner> findByParentIdAndIdNot(Integer parentId, Integer excludeId);

    @Query("SELECT p.id FROM Partner p WHERE p.parent.id = :parentId")
    List<Integer> findIdsByParentId(@Param("parentId") Integer parentId);

    @Query("""
            SELECT p FROM Partner p
            WHERE p.status = 'ACTIVE'
              AND p.isTrial = false
            """)
    List<Partner> findActiveNonTrialPartners();
}
