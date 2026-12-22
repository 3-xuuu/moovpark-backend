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

    boolean existsByJobApplicationIdAndStatusIn(Integer jobApplicationId, List<InterviewStatus> statuses);

    List<JobInterview> findByJobApplicationIdAndStatusIn(Integer jobApplicationId, List<InterviewStatus> statuses);

    /** Lịch phỏng vấn của một tổ chức và các chi nhánh, từ mốc `since` trở đi. Cùng phạm vi với findOwnedOrChildJobPost. */
    @org.springframework.data.jpa.repository.Query("""
            select i from JobInterview i
            where i.scheduledAt >= :since
              and i.jobApplicationId in (
                select a.id from JobApplication a
                where a.jobPostId in (
                  select p.id from JobPost p
                  where p.partnerId = :partnerId
                     or p.partnerId in (select c.id from Partner c where c.parentId = :partnerId)))
            order by i.scheduledAt desc""")
    List<JobInterview> findByPartnerSince(@org.springframework.data.repository.query.Param("partnerId") Integer partnerId,
                                          @org.springframework.data.repository.query.Param("since") LocalDateTime since);

    @org.springframework.data.jpa.repository.Query("""
            select i from JobInterview i
            where i.status in :statuses
              and i.jobApplicationId in (
                select a.id from JobApplication a
                where a.jobPostId in (
                  select p.id from JobPost p
                  where p.partnerId = :partnerId
                     or p.partnerId in (select c.id from Partner c where c.parentId = :partnerId)))""")
    List<JobInterview> findByPartnerAndStatusIn(@org.springframework.data.repository.query.Param("partnerId") Integer partnerId,
                                                @org.springframework.data.repository.query.Param("statuses") List<InterviewStatus> statuses);

    /**
     * Candidate rộng cho InterviewAutoCloseJob: mọi phòng chưa terminal mà giờ
     * hẹn đã ở quá khứ. Lọc chính xác theo scheduledAt+duration+grace ở tầng Java
     * (duration khác nhau từng dòng, không đẩy gọn vào JPQL được).
     */
    List<JobInterview> findByStatusInAndScheduledAtBefore(List<InterviewStatus> statuses, LocalDateTime before);
}
