package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyQuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface AcademyQuizQuestionRepository extends JpaRepository<AcademyQuizQuestion, Integer> {

    List<AcademyQuizQuestion> findByQuizIdOrderBySortOrderAscIdAsc(Integer quizId);

    void deleteByQuizId(Integer quizId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyQuizQuestion q SET q.questionI18n = :i18n WHERE q.id = :id")
    int updateQuestionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyQuizQuestion q SET q.explanationI18n = :i18n WHERE q.id = :id")
    int updateExplanationI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
