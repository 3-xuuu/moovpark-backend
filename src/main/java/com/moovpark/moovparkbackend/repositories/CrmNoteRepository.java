package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmNoteRepository extends JpaRepository<CrmNote, Integer> {

    List<CrmNote> findByContactIdOrderByOccurredAtDesc(Integer contactId);
}
