package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    List<Notification> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    // Lọc theo type: "teacher" hoặc "parent"
    List<Notification> findByPartnerIdAndTypeOrderByCreatedAtDesc(Integer partnerId, String type);

    /**
     * Paginated query — type optional, search optional.
     * WHY single query (khong 2-query): Notification entity flat, no JOIN FETCH collection.
     * WHY ORDER BY createdAt DESC: admin xem notif moi nhat truoc.
     */
    @Query("""
            SELECT n FROM Notification n
            WHERE n.partnerId = :partnerId
              AND n.recipientUserId IS NULL
              AND (:type = '' OR n.type = :type)
              AND (:search = '' OR
                   LOWER(n.title)   LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(n.message) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY n.createdAt DESC
            """)
    Page<Notification> pageByPartner(
            @Param("partnerId") Integer partnerId,
            @Param("type") String type,
            @Param("search") String search,
            Pageable pageable);

    /**
     * Branch delegation (P7): cô lập danh sách theo zone gửi.
     *
     * <p>WHY filter cả partnerId LẪN branchId: partnerId = root (mọi notif của
     * tenant cùng root); thêm branchId = zone để zone CHỈ thấy notif của CHÍNH
     * mình, KHÔNG thấy notif root broadcast (branch null) hay zone anh em. Root
     * caller dùng {@link #pageByPartner} (branch null param) để thấy TẤT CẢ.</p>
     */
    @Query("""
            SELECT n FROM Notification n
            WHERE n.partnerId = :partnerId
              AND n.branchId = :branchId
              AND n.recipientUserId IS NULL
              AND (:type = '' OR n.type = :type)
              AND (:search = '' OR
                   LOWER(n.title)   LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(n.message) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY n.createdAt DESC
            """)
    Page<Notification> pageByPartnerAndBranch(
            @Param("partnerId") Integer partnerId,
            @Param("branchId") Integer branchId,
            @Param("type") String type,
            @Param("search") String search,
            Pageable pageable);
}
