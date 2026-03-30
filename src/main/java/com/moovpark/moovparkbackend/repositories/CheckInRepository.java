package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CheckInRepository extends JpaRepository<CheckIn, Integer> {

    Optional<CheckIn> findByScheduleId(Integer scheduleId);

    List<CheckIn> findByTeacherId(Integer teacherId);

    boolean existsByScheduleId(Integer scheduleId);
}
