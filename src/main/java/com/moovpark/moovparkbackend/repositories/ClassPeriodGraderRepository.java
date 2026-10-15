package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassPeriodGrader;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ClassPeriodGraderRepository extends JpaRepository<ClassPeriodGrader, Integer> {

    List<ClassPeriodGrader> findByClassIdAndPeriodId(Integer classId, Integer periodId);

    List<ClassPeriodGrader> findByTeacherId(Integer teacherId);

    boolean existsByClassIdAndPeriodIdAndTeacherId(Integer classId, Integer periodId, Integer teacherId);

    @Modifying
    @Query("DELETE FROM ClassPeriodGrader g WHERE g.classId = :classId AND g.periodId = :periodId")
    void deleteByClassIdAndPeriodId(@Param("classId") Integer classId, @Param("periodId") Integer periodId);
}
