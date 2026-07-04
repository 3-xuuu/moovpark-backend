package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Integer> {

    List<Lesson> findByCourseId(Integer courseId);

    /** Batch cho public landing — lay lesson cua nhieu course 1 query (tranh N+1). */
    List<Lesson> findByCourseIdIn(List<Integer> courseIds);

    // Targeted UPDATE cho i18n — Lesson có 3 field translatable, fan-out song song
    // (TranslationListener @Async). Load-modify-save cả entity gây race ghi đè null
    // giữa các thread; UPDATE 1 cột serialize an toàn (pattern như BlogPost).

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Lesson l SET l.titleI18n = :i18n WHERE l.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Lesson l SET l.contentI18n = :i18n WHERE l.id = :id")
    int updateContentI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Lesson l SET l.descriptionI18n = :i18n WHERE l.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
