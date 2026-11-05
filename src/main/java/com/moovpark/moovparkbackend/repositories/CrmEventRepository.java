package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CrmEventRepository extends JpaRepository<CrmEvent, Integer> {

    boolean existsBySvixId(String svixId);

    List<CrmEvent> findByContactIdOrderByOccurredAtDesc(Integer contactId);

    /** Lần nhận sự kiện gần nhất theo loại, phục vụ màn trạng thái Meta Lead Ads. */
    Optional<CrmEvent> findFirstByTypeOrderByOccurredAtDescIdDesc(String type);

    /** Đếm sự kiện sau một mốc, ví dụ lead Meta trong 24h. */
    long countByTypeAndOccurredAtAfter(String type, LocalDateTime after);
}
