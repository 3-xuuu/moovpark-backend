package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Integer> {

    boolean existsByJobPostIdAndTalentProfileId(Integer jobPostId, Integer talentProfileId);

    /** Gia sư đã tự ứng tuyển vào một tin nào đó của tổ chức này (mở liên hệ miễn phí ở /tutors). */
    @Query("""
            SELECT COUNT(a) > 0 FROM JobApplication a JOIN JobPost j ON j.id = a.jobPostId
            WHERE a.talentProfileId = :profileId AND j.partnerId = :partnerId
            """)
    boolean existsApplicationToPartner(@Param("profileId") Integer profileId, @Param("partnerId") Integer partnerId);

    Page<JobApplication> findByJobPostIdOrderByCreatedAtDesc(Integer jobPostId, Pageable pageable);

    List<JobApplication> findByTalentProfileIdOrderByCreatedAtDesc(Integer talentProfileId);

    Optional<JobApplication> findByIdAndJobPostId(Integer id, Integer jobPostId);

    /** Khoá dòng hồ sơ: hai lần bấm "Hẹn phỏng vấn" cùng lúc không được tạo hai buổi hẹn. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from JobApplication a where a.id = :id")
    Optional<JobApplication> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Integer id);

    long countByJobPostId(Integer jobPostId);

    /**
     * Đếm hồ sơ theo tin, gộp 1 query cho CẢ trang tin — thay cho vòng lặp
     * {@code countByJobPostId} mỗi dòng ở listJobPosts (N+1: 25 tin = 26 query).
     *
     * <p>Trả về [jobPostId, tổng số, số chưa xử lý (stage=NEW)] để trang danh
     * sách hiện được badge "N mới" — trước đây chỉ có tổng nên center có nhiều
     * tin không biết tin nào đang có hồ sơ cần xem.</p>
     *
     * <p>Tin KHÔNG có hồ sơ nào sẽ không xuất hiện trong kết quả (GROUP BY bỏ
     * qua) — caller phải default về 0, đừng giả định mọi id đều có dòng.</p>
     */
    @Query("""
            SELECT a.jobPostId, COUNT(a), SUM(CASE WHEN a.stage = :newStage THEN 1 ELSE 0 END)
            FROM JobApplication a
            WHERE a.jobPostId IN :jobPostIds
            GROUP BY a.jobPostId
            """)
    List<Object[]> countsByJobPostIds(@Param("jobPostIds") List<Integer> jobPostIds,
                                      @Param("newStage") ApplicationStage newStage);
}
