package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmNote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmNoteRepository extends JpaRepository<CrmNote, Integer> {

    java.util.Optional<CrmNote> findByAuthorUserIdAndClientRequestId(Integer authorUserId, String clientRequestId);


    Page<CrmNote> findByContactId(Integer contactId, Pageable pageable);
}
