package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassCancellationChoice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ClassCancellationChoiceRepository extends JpaRepository<ClassCancellationChoice,Integer> {
    Optional<ClassCancellationChoice> findByStudentIdAndClassId(Integer student,Integer clazz);

    List<ClassCancellationChoice> findByClassId(Integer clazz);

    List<ClassCancellationChoice> findByStudentId(Integer student);
}
