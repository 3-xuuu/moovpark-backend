package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentPickup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentPickupRepository extends JpaRepository<StudentPickup, Integer> {

    List<StudentPickup> findTop50ByStudentIdOrderByPickedUpAtDescIdDesc(Integer studentId);
}
