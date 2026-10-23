package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Xem WHY {@code subjectType} bắt buộc trong mọi điều kiện: {@link PayrollItemRepository}.
 *
 * <p>{@code partnerIds} = các đơn vị ký được tính (P4.10, docs/ROLE_FUNCTION_MAP.md §11.13):
 * nhân viên thuộc đúng một node nên hợp đồng của họ đi theo NGƯỜI — truyền cả cây; giáo
 * viên dạy nhiều chi nhánh có một hợp đồng với mỗi đơn vị — truyền đúng đơn vị đang trả.</p>
 */
@Repository
public interface StaffCompensationRepository extends JpaRepository<StaffCompensation, Integer> {

    /** Hợp đồng đang mở của một người trong các đơn vị ký {@code partnerIds} (xem V12). */
    List<StaffCompensation> findBySubjectTypeAndStaffIdAndPartnerIdInAndEffectiveToIsNull(
            PayrollSubjectType subjectType, Integer staffId, Collection<Integer> partnerIds);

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
              AND c.partnerId IN :partnerIds
              AND c.effectiveFrom <= :asOf
              AND (c.effectiveTo IS NULL OR c.effectiveTo > :asOf)
            """)
    Optional<StaffCompensation> findEffectiveAt(@Param("subjectType") PayrollSubjectType subjectType,
                                                @Param("staffId") Integer staffId,
                                                @Param("partnerIds") Collection<Integer> partnerIds,
                                                @Param("asOf") LocalDate asOf);

    /** {@link #findEffectiveAt} cho nhiều người cùng loại trong 1 câu (tạo kỳ lương). */
    @Query("""
            SELECT c FROM StaffCompensation c
            WHERE c.subjectType = :subjectType
              AND c.staffId IN :staffIds
              AND c.partnerId IN :partnerIds
              AND c.effectiveFrom <= :asOf
              AND (c.effectiveTo IS NULL OR c.effectiveTo > :asOf)
            """)
    List<StaffCompensation> findEffectiveAtForStaffIn(@Param("subjectType") PayrollSubjectType subjectType,
                                                      @Param("staffIds") Collection<Integer> staffIds,
                                                      @Param("partnerIds") Collection<Integer> partnerIds,
                                                      @Param("asOf") LocalDate asOf);

    List<StaffCompensation> findBySubjectTypeAndStaffIdAndPartnerIdInOrderByEffectiveFromDesc(
            PayrollSubjectType subjectType, Integer staffId, Collection<Integer> partnerIds);

    List<StaffCompensation> findByPartnerIdOrderByEffectiveFromDesc(Integer partnerId);

    List<StaffCompensation> findBySubjectTypeAndStaffIdAndEffectiveToIsNullOrderByIdAsc(
            PayrollSubjectType subjectType, Integer staffId);

    List<StaffCompensation> findByPartnerIdInOrderByEffectiveFromDesc(Collection<Integer> partnerIds);
}
