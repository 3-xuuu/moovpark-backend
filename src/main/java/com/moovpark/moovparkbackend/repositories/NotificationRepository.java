package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

/**
 * Danh sách notification đi qua {@link JpaSpecificationExecutor} +
 * {@code NotificationScope.spec()} — MỘT nguồn duy nhất cho "ai thấy thông báo nào",
 * dùng chung với kiểm-một-bản-ghi ({@code NotificationScope.matches}). Xem
 * {@link com.moovpark.moovparkbackend.services.NotificationScope}.
 */
@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer>,
        JpaSpecificationExecutor<Notification> {
}
