package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmTaskRepository extends JpaRepository<CrmTask, Integer> {

    List<CrmTask> findByContactIdOrderByDueAtAsc(Integer contactId);

    Page<CrmTask> findByAssigneeUserIdAndDoneAtIsNull(Integer assigneeUserId, Pageable pageable);
}
