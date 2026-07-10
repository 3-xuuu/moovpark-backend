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
     * Đếm số notification CHƯA ĐỌC của user trong 1 partner + type filter.
     *
     * <p><b>WHY NOT EXISTS subquery (KHÔNG dùng LEFT JOIN ... ON):</b> JPQL
     * non-association LEFT JOIN (JPA 2.1+) đôi khi bị Hibernate translate ra
     * SQL không như kỳ vọng — đặc biệt khi combine với COUNT (duplicates do
     * Cartesian). NOT EXISTS rõ ràng + tối ưu tốt trên PostgreSQL (semi-join,
     * dừng ngay khi tìm thấy 1 row matching) → kết quả nhất quán.</p>
     *
     * <p><b>WHY filter type optional (empty string = no filter):</b> caller
     * truyền "" khi muốn count all, "teacher" / "parent" khi narrow. Tránh
     * 2 method với signature gần giống.</p>
     */
    @Query("""
            SELECT COUNT(n) FROM Notification n
            WHERE n.partnerId = :partnerId
              AND (:type = '' OR n.type = :type)
              AND (n.recipientUserId IS NULL OR n.recipientUserId = :userId)
              AND NOT EXISTS (
                  SELECT 1 FROM NotificationRead nr
                  WHERE nr.notificationId = n.id AND nr.userId = :userId
              )
            """)
    long countUnread(@Param("partnerId") Integer partnerId,
                     @Param("userId") Integer userId,
                     @Param("type") String type);

    /**
     * Bien the SCOPED cua {@link #countUnread} — chi dem notification ma audience
     * (phu huynh/giao vien) THUC SU thay: broadcast (classId null) HOAC trung
     * mot trong cac lop cua ho.
     *
     * <p><b>WHY caller phai truyen list != rong:</b> JPQL {@code IN ()} loi tren
     * 1 so DB. Service thay rong bang sentinel {@code [-1]} (khong id thuc nao =
     * -1) → nhanh {@code n.classId IS NULL} van phu broadcast.</p>
     */
    @Query("""
            SELECT COUNT(n) FROM Notification n
            WHERE n.partnerId = :partnerId
              AND (:type = '' OR n.type = :type)
              AND (n.classId IS NULL OR n.classId IN :classIds)
              AND (n.recipientUserId IS NULL OR n.recipientUserId = :userId)
              AND NOT EXISTS (
                  SELECT 1 FROM NotificationRead nr
                  WHERE nr.notificationId = n.id AND nr.userId = :userId
              )
            """)
    long countUnreadScoped(@Param("partnerId") Integer partnerId,
                           @Param("userId") Integer userId,
                           @Param("type") String type,
                           @Param("classIds") List<Integer> classIds);

    /**
     * Bulk mark-as-read: insert read rows cho mọi notification của partner
     * mà user chưa có row tương ứng.
     *
     * <p><b>WHY native SQL với SELECT ... WHERE NOT EXISTS:</b> JPA không
     * có cách elegant để "INSERT từ SELECT trừ những row đã tồn tại". Native
     * SQL ngắn + idempotent (chạy nhiều lần không tạo duplicate).</p>
     *
     * <p><b>WHY @Modifying + @Transactional ở caller:</b> JPA repo @Modifying
     * cần outer transaction; service layer đã có @Transactional.</p>
     */
    @Modifying
    @Query(value = """
            INSERT INTO notification_reads (notification_id, user_id, read_at)
            SELECT n.id, :userId, NOW()
            FROM notifications n
            WHERE n.partner_id = :partnerId
              AND (:type = '' OR n.type = :type)
              AND (n.recipient_user_id IS NULL OR n.recipient_user_id = :userId)
              AND NOT EXISTS (
                  SELECT 1 FROM notification_reads nr
                  WHERE nr.notification_id = n.id AND nr.user_id = :userId
              )
            """, nativeQuery = true)
    int markAllAsRead(@Param("partnerId") Integer partnerId,
                      @Param("userId") Integer userId,
                      @Param("type") String type);
}
