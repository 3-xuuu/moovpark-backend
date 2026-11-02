package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmTaskRepository extends JpaRepository<CrmTask, Integer> {

    Page<CrmTask> findByContactId(Integer contactId, Pageable pageable);

    org.springframework.data.domain.Slice<CrmTask> findByContactIdAndDueAtLessThan(
            Integer contactId, java.time.LocalDateTime before, Pageable pageable);

    java.util.List<CrmTask> findByContactIdAndDueAt(Integer contactId, java.time.LocalDateTime at);

    /** [contactId, hạn sớm nhất] của việc còn mở, cho một lô khách (bảng deal): một câu cho cả trang. */
    @org.springframework.data.jpa.repository.Query("SELECT t.contactId, MIN(t.dueAt) FROM CrmTask t WHERE t.contactId IN :ids AND t.doneAt IS NULL GROUP BY t.contactId")
    java.util.List<Object[]> earliestOpenDueByContact(@org.springframework.data.repository.query.Param("ids") java.util.Collection<Integer> ids);

    /** Việc còn mở của khách, hạn sớm nhất trước (khối Focus). */
    java.util.List<CrmTask> findByContactIdAndDoneAtIsNullOrderByDueAtAsc(Integer contactId, Pageable pageable);

    Page<CrmTask> findByAssigneeUserIdAndDoneAtIsNull(Integer assigneeUserId, Pageable pageable);
}
