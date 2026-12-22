package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.InterviewRequest;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.EmployerInterview;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.InterviewHostToken;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.JobInterviewMailer;
import com.moovpark.moovparkbackend.services.JobInterviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Phỏng vấn video cho Talent Lite. Cùng bảng, cùng phòng HybeLive, cùng trang ứng viên với MoovOS
 * ({@link JobInterviewService}); lớp này chỉ thêm luật riêng của Lite:
 * <ul>
 *   <li>mỗi hồ sơ một buổi hẹn đang mở; muốn đổi giờ thì dời lịch;</li>
 *   <li>hẹn từ vòng Mới nộp hoặc Sàng lọc thì hồ sơ tự sang vòng Phỏng vấn, ứng viên chỉ nhận một email (thư mời);</li>
 *   <li>dời và hủy đều báo ứng viên qua email.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentEmployerInterviewService {

    public static final String TIME_INVALID = "TALENT_INTERVIEW_TIME_INVALID";
    public static final String ALREADY_SCHEDULED = "TALENT_INTERVIEW_EXISTS";
    public static final String CLOSED = "TALENT_INTERVIEW_CLOSED";
    public static final String APPLICATION_CLOSED = "TALENT_APPLICATION_CLOSED";

    static final int MAX_DAYS_AHEAD = 90;
    private static final int DEFAULT_MINUTES = 30;
    private static final int MIN_MINUTES = 15;
    private static final int MAX_MINUTES = 180;
    /** Buổi cũ hơn mốc này không còn ích cho việc tuyển, và giữ danh sách ngắn. */
    private static final int HISTORY_DAYS = 90;
    private static final Set<ApplicationStage> BEFORE_INTERVIEW = Set.of(ApplicationStage.NEW, ApplicationStage.SCREENING);

    private final JobInterviewRepository interviews;
    private final JobApplicationRepository applications;
    private final JobPostRepository jobPosts;
    private final TalentProfileRepository profiles;
    private final PartnerRepository partners;
    private final TalentPosterAccess posterAccess;
    private final JobInterviewService shared;
    private final JobInterviewMailer mailer;
    private final ProGuidePassTokenFactory tokens;
    private final HybeLiveSessionClient hybeLive;

    @Transactional(readOnly = true)
    public List<EmployerInterview> list(Integer partnerId) {
        List<JobInterview> found = interviews.findByPartnerSince(partnerId, now().minusDays(HISTORY_DAYS));
        Map<Integer, JobApplication> apps = byId(applications.findAllById(
                found.stream().map(JobInterview::getJobApplicationId).distinct().toList()), JobApplication::getId);
        Map<Integer, JobPost> posts = byId(jobPosts.findAllById(
                apps.values().stream().map(JobApplication::getJobPostId).distinct().toList()), JobPost::getId);
        Map<Integer, TalentProfile> people = byId(profiles.findAllById(
                apps.values().stream().map(JobApplication::getTalentProfileId).distinct().toList()), TalentProfile::getId);
        return found.stream().map(i -> {
            JobApplication app = apps.get(i.getJobApplicationId());
            return view(i, app, posts.get(app.getJobPostId()), people.get(app.getTalentProfileId()));
        }).toList();
    }

    @Transactional
    public EmployerInterview schedule(Integer applicationId, Integer partnerId, InterviewRequest request) {
        posterAccess.assertCanRecruit(partnerId);
        JobApplication application = applications.findByIdForUpdate(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        JobPost post = ownedPost(application, partnerId);
        assertUndecided(application);
        if (interviews.existsByJobApplicationIdAndStatusIn(applicationId, TalentOpenInterviews.OPEN)) {
            throw new BusinessException(ALREADY_SCHEDULED, "This applicant already has an interview. Change its time instead.");
        }
        JobInterview interview = interviews.save(JobInterview.builder()
                .jobApplicationId(applicationId)
                .scheduledAt(checkedTime(request.scheduledAt()))
                .durationMinutes(checkedMinutes(request.durationMinutes()))
                .note(cleanNote(request.note()))
                .status(InterviewStatus.SCHEDULED)
                .build());
        if (BEFORE_INTERVIEW.contains(application.getStage())) {
            // Không bắn JobApplicationStageChangedEvent: thư mời đã nói đủ, thư "sẽ gửi lịch cho bạn" ngay trước nó chỉ gây rối.
            application.moveTo(ApplicationStage.INTERVIEW);
            applications.save(application);
        }
        mailer.invited(interview, post, application);
        log.info("Lite interview scheduled: id={}, application={}, partner={}", interview.getId(), applicationId, partnerId);
        return view(interview, application, post);
    }

    @Transactional
    public EmployerInterview reschedule(Integer interviewId, Integer partnerId, InterviewRequest request) {
        Owned owned = owned(interviewId, partnerId);
        JobInterview interview = owned.interview();
        if (interview.getStatus() != InterviewStatus.SCHEDULED) {
            throw new BusinessException(CLOSED, "Only an interview that has not started can be moved.");
        }
        assertUndecided(owned.application());
        interview.setScheduledAt(checkedTime(request.scheduledAt()));
        interview.setDurationMinutes(checkedMinutes(request.durationMinutes()));
        interview.setNote(cleanNote(request.note()));
        interviews.save(interview);
        mailer.rescheduled(interview, owned.post(), owned.application());
        return view(interview, owned.application(), owned.post());
    }

    @Transactional
    public EmployerInterview cancel(Integer interviewId, Integer partnerId) {
        Owned owned = owned(interviewId, partnerId);
        JobInterview interview = owned.interview();
        // Bấm lại (mạng chập chờn) không gửi thư hủy lần hai.
        if (interview.getStatus() == InterviewStatus.CANCELLED) return view(interview, owned.application(), owned.post());
        assertOpen(interview);
        interview.setStatus(InterviewStatus.CANCELLED);
        interviews.save(interview);
        mailer.cancelled(interview, owned.post(), owned.application());
        return view(interview, owned.application(), owned.post());
    }

    @Transactional
    public EmployerInterview complete(Integer interviewId, Integer partnerId) {
        Owned owned = owned(interviewId, partnerId);
        JobInterview interview = owned.interview();
        if (interview.getStatus() != InterviewStatus.COMPLETED) {
            assertOpen(interview);
            interview.setStatus(InterviewStatus.COMPLETED);
            interviews.save(interview);
        }
        return view(interview, owned.application(), owned.post());
    }

    /**
     * Token làm chủ phòng. Lite không có dòng trong {@code users} nên định danh theo tổ chức, tách hẳn khỏi
     * {@code moovpark:interviewer:} (MoovOS) và {@code moovpark:talent:} (ứng viên) để HybeLive không nhầm vai.
     */
    @Transactional(readOnly = true)
    public InterviewHostToken hostToken(Integer interviewId, Integer partnerId) {
        Owned owned = owned(interviewId, partnerId);
        assertOpen(owned.interview());
        assertUndecided(owned.application());
        Partner org = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Organisation not found."));
        String host = "moovpark:employer:" + partnerId;
        return new InterviewHostToken(tokens.mintToken(host, org.getName(), org.getName(), org.getEmail()),
                hybeLive.getBaseUrl(), tokens.getAccessTokenMinutes(), host, org.getName());
    }

    @Transactional
    public EmployerInterview openRoom(Integer interviewId, Integer partnerId, String code) {
        Owned owned = owned(interviewId, partnerId);
        JobInterview interview = owned.interview();
        // Mất mạng lúc nhận trả lời thì web gửi lại cùng mã phòng: đã ghi rồi thì không gửi thư mời lần hai.
        if (interview.getStatus() == InterviewStatus.LIVE && code.equals(interview.getHybeliveCode())) {
            return view(interview, owned.application(), owned.post());
        }
        assertOpen(interview);
        assertUndecided(owned.application());
        return view(shared.markLive(interviewId, partnerId, code, null), owned.application(), owned.post());
    }

    // ───────────────────────────── private ─────────────────────────────

    private record Owned(JobInterview interview, JobApplication application, JobPost post) {}

    /** Buổi phỏng vấn của tổ chức khác trả 404, không phải 403: không để lộ là id đó có tồn tại. */
    private Owned owned(Integer interviewId, Integer partnerId) {
        posterAccess.assertCanRecruit(partnerId);
        JobInterview interview = interviews.findById(interviewId).orElseThrow(TalentEmployerInterviewService::notFound);
        JobApplication application = applications.findById(interview.getJobApplicationId())
                .orElseThrow(TalentEmployerInterviewService::notFound);
        return new Owned(interview, application, ownedPost(application, partnerId));
    }

    private JobPost ownedPost(JobApplication application, Integer partnerId) {
        return jobPosts.findOwnedOrChildJobPost(application.getJobPostId(), partnerId)
                .orElseThrow(TalentEmployerInterviewService::notFound);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Interview not found.");
    }

    private static void assertOpen(JobInterview interview) {
        if (!TalentOpenInterviews.OPEN.contains(interview.getStatus())) {
            throw new BusinessException(CLOSED, "This interview has already ended or been cancelled.");
        }
    }

    /** Hồ sơ bị từ chối hoặc đã tuyển từ nơi khác (quản trị MoovOS): không mời người đó vào phòng nữa. */
    private static void assertUndecided(JobApplication application) {
        if (application.getStage().isTerminal()) {
            throw new BusinessException(APPLICATION_CLOSED, "This application has already been decided.");
        }
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private static LocalDateTime checkedTime(LocalDateTime at) {
        LocalDateTime now = now();
        if (at.isBefore(now) || at.isAfter(now.plusDays(MAX_DAYS_AHEAD))) {
            throw new BusinessException(TIME_INVALID,
                    "Pick a time in the future, at most " + MAX_DAYS_AHEAD + " days ahead.", Map.of("maxDays", MAX_DAYS_AHEAD));
        }
        return at;
    }

    private static int checkedMinutes(Integer minutes) {
        return minutes == null ? DEFAULT_MINUTES : Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, minutes));
    }

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private EmployerInterview view(JobInterview interview, JobApplication application, JobPost post) {
        return view(interview, application, post, profiles.findById(application.getTalentProfileId()).orElse(null));
    }

    private static EmployerInterview view(JobInterview i, JobApplication app, JobPost post, TalentProfile person) {
        // Xóa tài khoản thì mã phòng cũng bị xóa: không còn biết phòng đã mở hay chưa, nên không báo là "chưa mở".
        boolean erased = person == null || TalentPrivacyService.isErased(person);
        return new EmployerInterview(i.getId(), app.getId(), app.getJobPostId(), post == null ? null : post.getTitle(),
                erased ? null : person.getFullName(), i.getScheduledAt(), i.getDurationMinutes(), i.getNote(),
                i.getStatus(), erased || i.getHybeliveCode() != null);
    }

    private static <T> Map<Integer, T> byId(List<T> rows, Function<T, Integer> id) {
        return rows.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
