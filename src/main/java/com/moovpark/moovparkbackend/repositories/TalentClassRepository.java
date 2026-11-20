package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TalentClassRepository extends JpaRepository<TalentClass, Integer>, JpaSpecificationExecutor<TalentClass> {

    Optional<TalentClass> findBySlug(String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TalentClass c where c.id = :id")
    Optional<TalentClass> findForUpdate(@Param("id") Integer id);

    long countByParentEmailHashAndStatusIn(String parentEmailHash, Collection<TalentClassStatus> statuses);

    @Query("""
            select count(c) > 0 from TalentClass c
            where c.contentHash = :hash and c.id <> :selfId and c.status in :statuses and c.createdAt >= :since
            """)
    boolean existsDuplicateContent(@Param("hash") String hash, @Param("selfId") Integer selfId,
                                   @Param("statuses") Collection<TalentClassStatus> statuses,
                                   @Param("since") LocalDateTime since);

    Page<TalentClass> findByStatusOrderByCreatedAtAsc(TalentClassStatus status, Pageable pageable);

    /** Lớp còn mở đã quá hạn (job hằng ngày xử lý từng lớp để chuyển lượt nhận về NOT_SELECTED). */
    @Query("select c.id from TalentClass c where c.status in :open and c.expiresAt < :now")
    List<Integer> findDueIds(@Param("open") Collection<TalentClassStatus> open, @Param("now") LocalDateTime now);
}
