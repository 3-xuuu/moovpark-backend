package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Faq;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface FaqRepository extends JpaRepository<Faq, Integer> {

    /** Lấy danh sách FAQ hoạt động của một Partner, sắp xếp theo thứ tự. */
    List<Faq> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);

    /** Lấy tất cả FAQ của một Partner (cho Admin). */
    List<Faq> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);

    /**
     * Update partial i18n cho question — chi cham 1 cot, tranh race condition khi
     * 2 listener thread (question + answer) cung load-modify-save → last writer
     * ghi de stale value cua field con lai.
     *
     * WHY @Modifying + clearAutomatically?
     *   → @Modifying yeu cau cho UPDATE/DELETE JPQL.
     *   → clearAutomatically=true xoa persistence context sau update — neu khong,
     *     entity FAQ trong session se giu state cu, lan get sau se sai.
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Faq f SET f.questionI18n = :i18n WHERE f.id = :id")
    int updateQuestionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Faq f SET f.answerI18n = :i18n WHERE f.id = :id")
    int updateAnswerI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
