package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentClassTake;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TalentClassTakeRepository extends JpaRepository<TalentClassTake, Integer> {

    List<TalentClassTake> findByClassIdOrderByCreatedAtAsc(Integer classId);

    Optional<TalentClassTake> findByIdAndClassId(Integer id, Integer classId);

    boolean existsByClassIdAndTakerTypeAndTakerRef(Integer classId, TalentClassTakerType type, Integer ref);

    long countByClassIdAndStatusIn(Integer classId, Collection<TalentClassTakeStatus> statuses);

    long countByTakerTypeAndTakerRefAndCreatedAtAfter(TalentClassTakerType type, Integer ref, LocalDateTime since);

    List<TalentClassTake> findByTakerTypeAndTakerRefOrderByCreatedAtDesc(TalentClassTakerType type, Integer ref);

    @Modifying
    @Query("delete from TalentClassTake t where t.takerType = :type and t.takerRef = :ref")
    int deleteByTaker(@Param("type") TalentClassTakerType type, @Param("ref") Integer ref);
}
