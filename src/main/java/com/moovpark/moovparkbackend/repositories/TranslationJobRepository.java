package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TranslationJob;
import com.moovpark.moovparkbackend.models.enums.TranslationJobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TranslationJobRepository extends JpaRepository<TranslationJob, Integer> {

    /** Job đang giữ ổ khóa của phạm vi. {@code partnerId} null = nội dung hệ thống. */
    @Query("""
            SELECT j FROM TranslationJob j
            WHERE ((:partnerId IS NULL AND j.partnerId IS NULL) OR j.partnerId = :partnerId)
              AND j.status IN :active
            ORDER BY j.createdAt DESC
            """)
    List<TranslationJob> findActive(@Param("partnerId") Integer partnerId,
                                    @Param("active") Collection<TranslationJobStatus> active);

    /** Job mới nhất của phạm vi (kể cả đã xong): FE hiện kết quả lần dịch gần nhất. */
    @Query("""
            SELECT j FROM TranslationJob j
            WHERE ((:partnerId IS NULL AND j.partnerId IS NULL) OR j.partnerId = :partnerId)
            ORDER BY j.createdAt DESC, j.id DESC
            """)
    List<TranslationJob> findRecent(@Param("partnerId") Integer partnerId,
                                    org.springframework.data.domain.Pageable pageable);

    /** Dọn job bị bỏ dở khi backend khởi động lại (luồng chạy nền chết cùng tiến trình). */
    List<TranslationJob> findByStatusIn(Collection<TranslationJobStatus> statuses);
}
