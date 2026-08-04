package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface JobInterviewRepository extends JpaRepository<JobInterview, Integer> {

    List<JobInterview> findByJobApplicationIdOrderByScheduledAtDesc(Integer jobApplicationId);

    List<JobInterview> findByJobApplicationIdInOrderByScheduledAtDesc(List<Integer> jobApplicationIds);

    /**
     * Candidate rộng cho InterviewAutoCloseJob: mọi phòng chưa terminal mà giờ
     * hẹn đã ở quá khứ. Lọc chính xác theo scheduledAt+duration+grace ở tầng Java
     * (duration khác nhau từng dòng, không đẩy gọn vào JPQL được).
     */
    List<JobInterview> findByStatusInAndScheduledAtBefore(List<InterviewStatus> statuses, LocalDateTime before);
}
