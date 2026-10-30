package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmTaskRepository extends JpaRepository<CrmTask, Integer> {

    Page<CrmTask> findByContactId(Integer contactId, Pageable pageable);

    Page<CrmTask> findByAssigneeUserIdAndDoneAtIsNull(Integer assigneeUserId, Pageable pageable);
}
