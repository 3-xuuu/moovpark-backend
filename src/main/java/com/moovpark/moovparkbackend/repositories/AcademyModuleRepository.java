package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface AcademyModuleRepository extends JpaRepository<AcademyModule, Integer> {

    List<AcademyModule> findByCourseIdOrderBySortOrderAscIdAsc(Integer courseId);

    /** Lấy chương của NHIỀU khoá trong 1 query — dùng khi build cây tránh N+1. */
    List<AcademyModule> findByCourseIdInOrderBySortOrderAscIdAsc(List<Integer> courseIds);

    long countByCourseId(Integer courseId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyModule m SET m.titleI18n = :i18n WHERE m.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
