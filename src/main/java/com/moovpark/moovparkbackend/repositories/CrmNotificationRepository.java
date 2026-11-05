package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface CrmNotificationRepository extends JpaRepository<CrmNotification, Long> {

    boolean existsByDedupeKey(String dedupeKey);

    Page<CrmNotification> findByUserIdOrderByCreatedAtDescIdDesc(Integer userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(Integer userId);

    /**
     * Đánh dấu đã đọc chỉ các thông báo CỦA người này: id của người khác bị bỏ qua, không lỗi, nên không dò được id.
     * {@code ids} null hoặc rỗng nghĩa là đọc hết.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmNotification n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL AND n.id IN :ids")
    int markRead(@Param("userId") Integer userId, @Param("ids") Collection<Long> ids, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmNotification n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL")
    int markAllRead(@Param("userId") Integer userId, @Param("now") LocalDateTime now);

    /** Giành quyền gửi email: chỉ một người gọi nhận được 1, nên email của một thông báo gửi đúng một lần. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmNotification n SET n.emailedAt = :now WHERE n.id = :id AND n.emailedAt IS NULL")
    int claimEmail(@Param("id") Long id, @Param("now") LocalDateTime now);

    /** Đánh dấu email đã hoãn. Điều kiện chống ghi đè: thông báo đã gửi hoặc đã hoãn thì giữ nguyên. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmNotification n SET n.emailDeferredAt = :now WHERE n.id = :id AND n.emailedAt IS NULL AND n.emailDeferredAt IS NULL")
    int markDeferred(@Param("id") Long id, @Param("now") LocalDateTime now);

    List<CrmNotification> findByDedupeKey(String dedupeKey);
}
