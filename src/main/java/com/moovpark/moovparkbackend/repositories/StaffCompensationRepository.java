package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StaffCompensation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface StaffCompensationRepository extends JpaRepository<StaffCompensation, Integer> {

    Optional<StaffCompensation> findByStaffIdAndEffectiveToIsNull(Integer staffId);

    /** Hợp đồng có hiệu lực tại {@code asOf} — dùng khi generate kỳ lương tháng cũ (backfill). */
    @Query("""
            SELECT c FROM StaffCompensation c
            WHERE c.staffId = :staffId
              AND c.effectiveFrom <= :asOf
              AND (c.effectiveTo IS NULL OR c.effectiveTo >= :asOf)
            """)
    Optional<StaffCompensation> findEffectiveAt(@Param("staffId") Integer staffId, @Param("asOf") LocalDate asOf);

    List<StaffCompensation> findByStaffIdOrderByEffectiveFromDesc(Integer staffId);

    List<StaffCompensation> findByPartnerIdOrderByEffectiveFromDesc(Integer partnerId);
}
