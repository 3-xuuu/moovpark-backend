package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.NotificationRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface NotificationReadRepository
        extends JpaRepository<NotificationRead, NotificationRead.PK> {

    /**
     * Lấy danh sách notificationId mà user đã đọc trong tập input.
     *
     * <p><b>WHY return Integer list (KHÔNG return full entity):</b> chỉ cần
     * biết "id nào đã đọc" để FE/service set flag isRead. Load full entity
     * sẽ kéo theo readAt (không dùng tới khi list) — lãng phí.</p>
     */
    @Query("""
            SELECT nr.notificationId FROM NotificationRead nr
            WHERE nr.userId = :userId
              AND nr.notificationId IN :notificationIds
            """)
    List<Integer> findReadIdsByUser(@Param("userId") Integer userId,
                                    @Param("notificationIds") Collection<Integer> notificationIds);

    /**
     * Bulk mark-as-read: insert read rows cho đúng tập {@code notificationIds} mà
     * user chưa có row tương ứng.
     *
     * <p><b>WHY nhận sẵn tập id (KHÔNG tự truy vấn partnerId/type ở đây):</b> tập id
     * phải là chính tập mà {@code NotificationScope} cho phép caller thấy — cùng một
     * rule với danh sách/kiểm-một-bản-ghi, xem
     * {@link com.moovpark.moovparkbackend.services.NotificationScope}. Trước Lô 2b,
     * hàm này tự tính lại điều kiện (chỉ partnerId + type) và bỏ qua audience/lớp/chi
     * nhánh → chèn read-row vượt quá tập thông báo caller thực sự thấy được.</p>
     *
     * <p><b>WHY native SQL với SELECT ... WHERE NOT EXISTS:</b> JPA không có cách
     * elegant để "INSERT từ SELECT trừ những row đã tồn tại". Native SQL ngắn +
     * idempotent (chạy nhiều lần không tạo duplicate).</p>
     *
     * <p><b>WHY @Modifying + @Transactional ở caller:</b> JPA repo @Modifying cần
     * outer transaction; service layer đã có @Transactional.</p>
     */
    @Modifying
    @Query(value = """
            INSERT INTO notification_reads (notification_id, user_id, read_at)
            SELECT n.id, :userId, NOW()
            FROM notifications n
            WHERE n.id IN :notificationIds
              AND NOT EXISTS (
                  SELECT 1 FROM notification_reads nr
                  WHERE nr.notification_id = n.id AND nr.user_id = :userId
              )
            """, nativeQuery = true)
    int markAllAsRead(@Param("userId") Integer userId,
                      @Param("notificationIds") Collection<Integer> notificationIds);
}
