package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmMessageClick;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CrmMessageClickRepository extends JpaRepository<CrmMessageClick, Long> {

    long countByMessageId(Integer messageId);
}
