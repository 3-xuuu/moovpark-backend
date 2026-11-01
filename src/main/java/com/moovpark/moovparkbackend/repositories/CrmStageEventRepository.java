package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmStageEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmStageEventRepository extends JpaRepository<CrmStageEvent, Integer> {

    Page<CrmStageEvent> findByContactId(Integer contactId, Pageable pageable);

    org.springframework.data.domain.Slice<CrmStageEvent> findByContactIdAndCreatedAtLessThan(
            Integer contactId, java.time.LocalDateTime before, Pageable pageable);

    java.util.List<CrmStageEvent> findByContactIdAndCreatedAt(Integer contactId, java.time.LocalDateTime at);
}
