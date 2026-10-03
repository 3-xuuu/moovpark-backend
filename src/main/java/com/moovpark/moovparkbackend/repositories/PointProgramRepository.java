package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointProgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PointProgramRepository extends JpaRepository<PointProgram, Integer> {

    Optional<PointProgram> findByRootPartnerId(Integer rootPartnerId);
}
