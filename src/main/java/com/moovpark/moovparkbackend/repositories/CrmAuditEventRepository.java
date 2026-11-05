package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CrmAuditEventRepository extends JpaRepository<CrmAuditEvent, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<CrmAuditEvent> {

    /** Số lần một người đã làm một thao tác từ mốc {@code since}: nền cho giới hạn mỗi ngày (reveal, export). */
    boolean existsByContactIdAndActionAndCreatedAtGreaterThanEqual(Integer contactId, String action, LocalDateTime since);

    long countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(Integer actorUserId, String action, LocalDateTime since);

    /** Lần gần nhất một thao tác xảy ra (ví dụ mở lại cầu dao). */
    @Query("SELECT MAX(e.createdAt) FROM CrmAuditEvent e WHERE e.action = :action")
    Optional<LocalDateTime> latestAt(@Param("action") String action);
}
