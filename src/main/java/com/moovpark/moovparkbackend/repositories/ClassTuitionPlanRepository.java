package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClassTuitionPlanRepository
        extends JpaRepository<ClassTuitionPlan, ClassTuitionPlan.ClassTuitionPlanId> {

    /** Mọi gói đã gắn vào 1 lớp — dropdown "chọn gói" lúc duyệt đăng ký (Pha 2). */
    @Query("""
            SELECT c FROM ClassTuitionPlan c
            JOIN FETCH c.tuitionPlan p
            WHERE c.classId = :classId AND p.effectiveTo IS NULL
            """)
    List<ClassTuitionPlan> findActiveByClassId(@Param("classId") Integer classId);

    /** Bản batch của {@link #findActiveByClassId} cho nhiều lớp — gom theo classId ở service. */
    @Query("""
            SELECT c FROM ClassTuitionPlan c
            JOIN FETCH c.tuitionPlan p
            WHERE c.classId IN :classIds AND p.effectiveTo IS NULL
            ORDER BY c.classId, c.id
            """)
    List<ClassTuitionPlan> findActiveByClassIdIn(@Param("classIds") java.util.Collection<Integer> classIds);

    Optional<ClassTuitionPlan> findByClassIdAndTuitionPlanId(Integer classId, Integer tuitionPlanId);

    void deleteByClassIdAndTuitionPlanId(Integer classId, Integer tuitionPlanId);
}
