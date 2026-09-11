package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Xem WHY {@code subjectType} bắt buộc trong mọi điều kiện: {@link PayrollItemRepository}. */
@Repository
public interface StaffCompensationRepository extends JpaRepository<StaffCompensation, Integer> {

    Optional<StaffCompensation> findBySubjectTypeAndStaffIdAndEffectiveToIsNull(
            PayrollSubjectType subjectType, Integer staffId);

    /**
     * Hợp đồng có hiệu lực tại {@code asOf} — dùng khi generate kỳ lương tháng cũ (backfill).
     *
     * <p>effectiveTo là mốc ĐÓNG (exclusive): hợp đồng cũ đóng ngày X thì hợp đồng mới
     * mở đúng ngày X. Dùng {@code >=} sẽ khớp cả hai tại asOf = X → Optional ném
     * IncorrectResultSize.</p>
     */
    @Query("""
            SELECT c FROM StaffCompensation c
            WHERE c.subjectType = :subjectType
              AND c.staffId = :staffId
              AND c.effectiveFrom <= :asOf
              AND (c.effectiveTo IS NULL OR c.effectiveTo > :asOf)
            """)
    Optional<StaffCompensation> findEffectiveAt(@Param("subjectType") PayrollSubjectType subjectType,
                                                @Param("staffId") Integer staffId,
                                                @Param("asOf") LocalDate asOf);

    List<StaffCompensation> findBySubjectTypeAndStaffIdOrderByEffectiveFromDesc(
            PayrollSubjectType subjectType, Integer staffId);

    List<StaffCompensation> findByPartnerIdOrderByEffectiveFromDesc(Integer partnerId);
}
