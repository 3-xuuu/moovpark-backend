package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmEventRepository extends JpaRepository<CrmEvent, Integer> {

    boolean existsBySvixId(String svixId);

    List<CrmEvent> findByContactIdOrderByOccurredAtDesc(Integer contactId);
}
