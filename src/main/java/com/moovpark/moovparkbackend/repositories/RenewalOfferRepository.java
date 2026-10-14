package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RenewalOfferRepository extends JpaRepository<RenewalOffer, Integer> {

    /** Số chỗ của lớp đang bị đề nghị tái tục giữ (còn OFFERED và chưa quá hạn giữ chỗ). */
    @Query("""
            SELECT COUNT(o) FROM RenewalOffer o
            WHERE o.toClassId = :classId AND o.status = com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus.OFFERED
              AND o.priorityHoldUntil > :now
            """)
    long countLiveByToClassId(@Param("classId") Integer classId, @Param("now") LocalDateTime now);

    Optional<RenewalOffer> findFirstByStudentIdAndToClassIdAndStatus(Integer studentId, Integer toClassId, RenewalOfferStatus status);

    Optional<RenewalOffer> findFirstByRegistrationRequestId(Integer registrationRequestId);

    List<RenewalOffer> findByRootTenantIdOrderByOfferedAtDesc(Integer rootTenantId);

    List<RenewalOffer> findByFromClassIdOrderByOfferedAtDesc(Integer fromClassId);

    List<RenewalOffer> findByStudentIdInAndStatusOrderByOfferedAtDesc(Collection<Integer> studentIds, RenewalOfferStatus status);

    List<RenewalOffer> findByStatusAndPriorityHoldUntilBefore(RenewalOfferStatus status, LocalDateTime before);
}
