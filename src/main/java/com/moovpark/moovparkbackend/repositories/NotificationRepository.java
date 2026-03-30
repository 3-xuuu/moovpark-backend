package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {

    List<Notification> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    // Lọc theo type: "teacher" hoặc "parent"
    List<Notification> findByPartnerIdAndTypeOrderByCreatedAtDesc(Integer partnerId, String type);
}
