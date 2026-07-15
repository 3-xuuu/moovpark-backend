package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LeadActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface LeadActivityRepository extends JpaRepository<LeadActivity, Integer> {

    /** Nhật ký của một lead — mới nhất trước (dòng thời gian trong màn chi tiết). */
    List<LeadActivity> findByLeadIdOrderByOccurredAtDesc(Integer leadId);

    /** Lead đã có ít nhất một lần chăm sóc — chặn chốt WON khi chưa từng liên hệ. */
    boolean existsByLeadId(Integer leadId);

    /**
     * Nhật ký của nhiều lead cùng lúc — nguồn tính activityCount + response-time
     * cho KPI. Một query cho cả cohort tháng, tránh N+1.
     */
    List<LeadActivity> findByLeadIdIn(List<Integer> leadIds);

    /**
     * Việc một staff đã làm trong khoảng thời gian, mới nhất trước.
     *
     * <p>Chủ trường bấm vào tên staff trên bảng xếp hạng để xem họ THỰC SỰ làm gì —
     * con số convert-rate không kể được rằng người này gọi 40 cuộc và không ai bắt máy.</p>
     */
    List<LeadActivity> findByActorStaffIdAndOccurredAtBetweenOrderByOccurredAtDesc(
            Integer actorStaffId, LocalDateTime from, LocalDateTime to);
}
