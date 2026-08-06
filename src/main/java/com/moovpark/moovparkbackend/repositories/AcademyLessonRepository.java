package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademyLesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface AcademyLessonRepository extends JpaRepository<AcademyLesson, Integer> {

    List<AcademyLesson> findByModuleIdOrderBySortOrderAscIdAsc(Integer moduleId);

    /**
     * Lấy bài của NHIỀU chương trong 1 query.
     *
     * <p>WHY: build cây khoá học = 1 query module + 1 query lesson, không phải
     * 1 + N. Danh sách rỗng phải được chặn ở service — {@code IN ()} rỗng là lỗi
     * cú pháp trên PostgreSQL.</p>
     */
    List<AcademyLesson> findByModuleIdInOrderBySortOrderAscIdAsc(List<Integer> moduleIds);

    Optional<AcademyLesson> findByModuleIdAndSlug(Integer moduleId, String slug);

    /**
     * Mọi bài có gắn "Thực hành ngay" — nguồn cho widget contextual help trong
     * dashboard (xem AcademyHelpServiceImpl). Không lọc theo khoá publish ở đây:
     * bảng lesson không tự biết course cha, service lọc sau khi đã có courseId.
     */
    @Query("SELECT l FROM AcademyLesson l WHERE l.practicePath IS NOT NULL AND l.practicePath <> ''")
    List<AcademyLesson> findAllWithPracticePath();

    // WHY tách 2 query thay vì 1 query trả Object[] 2 cột?
    //   Multi-select JPQL trả về List<Object[]> phải unwrap thủ công và im lặng vỡ
    //   khi khoá chưa có bài nào. Hai scalar query đọc thẳng, không cần cast.

    /** Tổng số bài của 1 khoá — để cập nhật cột denormalize lesson_count. */
    @Query("""
            SELECT COUNT(l) FROM AcademyLesson l
            JOIN AcademyModule m ON m.id = l.moduleId
            WHERE m.courseId = :courseId
            """)
    long countByCourseId(@Param("courseId") Integer courseId);

    /** Tổng thời lượng (giây) của 1 khoá — để cập nhật cột estimated_min. */
    @Query("""
            SELECT COALESCE(SUM(l.durationSec), 0) FROM AcademyLesson l
            JOIN AcademyModule m ON m.id = l.moduleId
            WHERE m.courseId = :courseId
            """)
    long sumDurationSecByCourseId(@Param("courseId") Integer courseId);

    /** Toàn bộ bài của 1 khoá (đã sắp xếp theo chương rồi tới bài). */
    @Query("""
            SELECT l FROM AcademyLesson l
            JOIN AcademyModule m ON m.id = l.moduleId
            WHERE m.courseId = :courseId
            ORDER BY m.sortOrder ASC, m.id ASC, l.sortOrder ASC, l.id ASC
            """)
    List<AcademyLesson> findAllByCourseId(@Param("courseId") Integer courseId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyLesson l SET l.titleI18n = :i18n WHERE l.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyLesson l SET l.contentHtmlI18n = :i18n WHERE l.id = :id")
    int updateContentHtmlI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE AcademyLesson l SET l.practiceLabelI18n = :i18n WHERE l.id = :id")
    int updatePracticeLabelI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
