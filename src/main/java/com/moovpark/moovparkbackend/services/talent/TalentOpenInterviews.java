package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.services.JobInterviewMailer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Đóng các buổi phỏng vấn còn mở khi chúng không diễn ra được nữa: hồ sơ đã có kết quả, hoặc tổ chức bị khoá.
 *
 * <p>Tách khỏi {@link TalentEmployerInterviewService} để nơi đổi vòng tuyển gọi được ngay TRONG transaction của nó: đổi vòng
 * thành công mà đóng lịch lỗi thì cả hai cùng hủy, không để lại buổi hẹn treo mà bấm lại cũng không sửa được.</p>
 */
@Component
@RequiredArgsConstructor
public class TalentOpenInterviews {

    static final List<InterviewStatus> OPEN = List.of(InterviewStatus.SCHEDULED, InterviewStatus.LIVE);

    private final JobInterviewRepository interviews;
    private final JobApplicationRepository applications;
    private final JobPostRepository jobPosts;
    private final TalentPosterAccess posterAccess;
    private final JobInterviewMailer mailer;

    /**
     * Gọi ngay sau khi đổi vòng. Chỉ áp cho tổ chức theo luật Lite; khách MoovOS giữ nguyên cách làm cũ.
     *
     * <p>Từ chối thì thư kết quả đã báo ứng viên, không gửi thêm thư hủy. Đã tuyển thì KHÔNG có thư nào khác
     * (JobApplicationEmailListener bỏ qua HIRED), nên phải gửi thư hủy, không thì ứng viên vẫn tới phỏng vấn.</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterStageChange(JobApplication application, JobPost post) {
        if (!application.getStage().isTerminal()) return;
        List<JobInterview> open = interviews.findByJobApplicationIdAndStatusIn(application.getId(), OPEN);
        if (open.isEmpty() || !posterAccess.isLite(post.getPartnerId())) return;
        open.forEach(i -> close(i, application, post, application.getStage() == ApplicationStage.HIRED));
    }

    /** Tổ chức bị khoá: họ không mở phòng hay hủy lịch được nữa, nên hủy hộ và báo từng ứng viên. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void afterSuspension(Integer partnerId) {
        for (JobInterview interview : interviews.findByPartnerAndStatusIn(partnerId, OPEN)) {
            JobApplication application = applications.findById(interview.getJobApplicationId()).orElse(null);
            JobPost post = application == null ? null : jobPosts.findById(application.getJobPostId()).orElse(null);
            if (post != null) close(interview, application, post, true);
        }
    }

    private void close(JobInterview interview, JobApplication application, JobPost post, boolean tellCandidate) {
        boolean live = interview.getStatus() == InterviewStatus.LIVE;
        interview.setStatus(live ? InterviewStatus.COMPLETED : InterviewStatus.CANCELLED);
        interviews.save(interview);
        // Phòng đã mở nghĩa là hai bên gặp nhau rồi: không còn gì để hủy.
        if (tellCandidate && !live) mailer.cancelled(interview, post, application);
    }
}
