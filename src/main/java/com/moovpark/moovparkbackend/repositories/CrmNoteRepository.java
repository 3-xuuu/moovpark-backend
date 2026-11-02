package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmNote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmNoteRepository extends JpaRepository<CrmNote, Integer> {

    java.util.Optional<CrmNote> findByAuthorUserIdAndClientRequestId(Integer authorUserId, String clientRequestId);


    Page<CrmNote> findByContactId(Integer contactId, Pageable pageable);

    /** Dòng thời gian theo con trỏ: ghi chú có mốc SỚM hơn {@code before} (đồng giờ với con trỏ lấy riêng bằng {@link #findByContactIdAndOccurredAt}). */
    org.springframework.data.domain.Slice<CrmNote> findByContactIdAndOccurredAtLessThan(
            Integer contactId, java.time.LocalDateTime before, Pageable pageable);

    java.util.List<CrmNote> findByContactIdAndOccurredAt(Integer contactId, java.time.LocalDateTime at);
}
