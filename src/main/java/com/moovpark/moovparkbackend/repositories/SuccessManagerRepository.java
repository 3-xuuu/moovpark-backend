package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SuccessManager;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SuccessManagerRepository extends JpaRepository<SuccessManager, Long> {
}
