package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiSuggestedQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface AiSuggestedQuestionRepository extends JpaRepository<AiSuggestedQuestion, Integer> {

    /** Câu hỏi gợi ý đang bật của partner, sắp theo thứ tự (public). */
    List<AiSuggestedQuestion> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);

    /** Tất cả câu hỏi gợi ý của partner (admin). */
    List<AiSuggestedQuestion> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /** Đếm để enforce trần 5 câu / partner. */
    long countByPartnerId(Integer partnerId);

    /**
     * Update partial i18n cho question — chỉ chạm 1 cột (mirror Faq).
     * clearAutomatically=true xóa persistence context sau update để lần get sau
     * không đọc state cũ.
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE AiSuggestedQuestion q SET q.questionI18n = :i18n WHERE q.id = :id")
    int updateQuestionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
