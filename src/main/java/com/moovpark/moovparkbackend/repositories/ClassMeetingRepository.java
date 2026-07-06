package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassMeeting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ClassMeetingRepository extends JpaRepository<ClassMeeting, Integer> {

    /** Lịch của 1 lớp, sắp xếp theo thời gian họp (gần nhất trước). */
    List<ClassMeeting> findByClassIdOrderByMeetingAtDesc(Integer classId);

    /**
     * Lịch cần nhắc: chưa bắn nhắc + giờ họp rơi vào cửa sổ [from, to] (now →
     * now+30'). Dùng bởi ClassMeetingReminderJob.
     */
    List<ClassMeeting> findByReminderSentAtIsNullAndMeetingAtBetween(LocalDateTime from, LocalDateTime to);
}
