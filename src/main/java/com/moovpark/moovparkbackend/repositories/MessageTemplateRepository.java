package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MessageTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, Integer> {

    /** Kịch bản trong phạm vi node (root thấy cả chi nhánh con). Chủ trường quản lý. */
    @Query("""
            SELECT t FROM MessageTemplate t
            WHERE t.partnerId = :partnerId
               OR t.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY t.sortOrder ASC, t.id ASC
            """)
    List<MessageTemplate> findAllByRootScope(@Param("partnerId") Integer partnerId);

    /** Chỉ kịch bản còn bật — cái staff nhìn thấy lúc soạn tin. */
    @Query("""
            SELECT t FROM MessageTemplate t
            WHERE (t.partnerId = :partnerId
                   OR t.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND t.active = TRUE
            ORDER BY t.sortOrder ASC, t.id ASC
            """)
    List<MessageTemplate> findActiveByRootScope(@Param("partnerId") Integer partnerId);

    /** Load kèm kiểm phạm vi trong một lần đi DB — dùng cho update/delete/dùng-thử. */
    @Query("""
            SELECT t FROM MessageTemplate t
            WHERE t.id = :id
              AND (t.partnerId = :partnerId
                   OR t.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
            """)
    Optional<MessageTemplate> findByIdInRootScope(@Param("id") Integer id,
                                                  @Param("partnerId") Integer partnerId);

    /**
     * Tăng bộ đếm bằng UPDATE nguyên tử, không phải read-modify-write.
     *
     * <p>WHY: hai staff chèn cùng một kịch bản trong cùng một giây sẽ đọc cùng giá trị
     * cũ rồi cùng ghi {@code n+1} — mất một lượt. Bộ đếm này chỉ là số liệu, nhưng đây
     * là một dòng SQL và không có lý do gì để nó sai.</p>
     */
    @Modifying
    @Query("UPDATE MessageTemplate t SET t.usageCount = t.usageCount + 1 WHERE t.id = :id")
    void incrementUsage(@Param("id") Integer id);
}
