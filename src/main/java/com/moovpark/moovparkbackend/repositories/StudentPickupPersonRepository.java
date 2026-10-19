package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentPickupPerson;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentPickupPersonRepository extends JpaRepository<StudentPickupPerson, Integer> {

    List<StudentPickupPerson> findByStudentIdAndActiveTrueOrderByIdAsc(Integer studentId);

    Optional<StudentPickupPerson> findByIdAndStudentId(Integer id, Integer studentId);
}
