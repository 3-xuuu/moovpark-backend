package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.MyTake;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.ParentContact;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.TakeResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentClassTake;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassTakeRepository;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

/**
 * "Nhận lớp" (docs/TALENT_PLAN.md Phase 2c): tổ chức Talent Lite hoặc gia sư cá nhân bấm nhận một lớp đang mở. Miễn phí, không Credits.
 *
 * <p>Mỗi (lớp, bên nhận) một lượt; một lớp nhận tối đa {@code max_takes} lượt đang chờ / được chọn (mặc định 5). Tổ chức nhận
 * thì có sẵn một tin nháp điền môn + khối (chưa qua duyệt tới khi họ tự gửi). Phụ huynh chọn qua link email (xem
 * {@link TalentClassOwnerService}); liên hệ phụ huynh chỉ lộ cho người được chọn.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentClassTakeService {

    private static final java.util.Set<TalentClassTakeStatus> ACTIVE = EnumSet.of(TalentClassTakeStatus.PENDING, TalentClassTakeStatus.CHOSEN);

    private final TalentClassRepository classes;
    private final TalentClassTakeRepository takes;
    private final TalentClassTokenService tokens;
    private final PartnerRepository partners;
    private final JobCategoryRepository jobCategories;
    private final JobPostService jobPosts;
    private final TalentPosterAccess posterAccess;
    private final ApplicationEventPublisher events;

    /** Số lượt nhận lớp tối đa của một bên nhận trong 24 giờ (chống nhận ào ạt để đào liên hệ). */
    @Value("${app.talent.class-take-daily-limit:30}")
    private int dailyLimit;

    // ───────────────────────────── nhận lớp ─────────────────────────────

    @Transactional
    public TakeResult takeAsEmployer(Integer partnerId, Integer classId) {
        var partner = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Organisation not found."));
        if (!posterAccess.canRecruit(partner)) {
            throw new BusinessException("TALENT_CLASS_TAKER_NOT_ALLOWED", "Your organisation cannot take classes right now.");
        }
        TalentClass c = lockOpen(classId);
        TalentClassTake take = addTake(c, TalentClassTakerType.EMPLOYER, partnerId);
        // Tin nháp: DRAFT, thuộc tổ chức, chưa qua duyệt tới khi họ tự gửi (luật Lite ở submitJobPost).
        take.setJobPostId(jobPosts.createJobPost(draftFor(c), partnerId).id());
        takes.save(take);
        notifyParent(take);
        return new TakeResult(take.getId(), classId, take.getStatus(), take.getJobPostId());
    }

    @Transactional
    public TakeResult takeAsTutor(Integer talentProfileId, Integer classId) {
        TalentClass c = lockOpen(classId);
        TalentClassTake take = addTake(c, TalentClassTakerType.TUTOR, talentProfileId);
        notifyParent(take);
        return new TakeResult(take.getId(), classId, take.getStatus(), null);
    }

    private TalentClass lockOpen(Integer classId) {
        TalentClass c = classes.findForUpdate(classId).orElseThrow(TalentClassService::notFound);
        if (!TalentClassService.isVisible(c)) {
            throw new BusinessException("TALENT_CLASS_NOT_OPEN", "This class is no longer open.");
        }
        return c;
    }

    private TalentClassTake addTake(TalentClass c, TalentClassTakerType type, Integer ref) {
        if (takes.existsByClassIdAndTakerTypeAndTakerRef(c.getId(), type, ref)) {
            throw new BusinessException("TALENT_CLASS_ALREADY_TAKEN", "You have already taken this class.");
        }
        if (takes.countByClassIdAndStatusIn(c.getId(), ACTIVE) >= c.getMaxTakes()) {
            throw new BusinessException("TALENT_CLASS_FULL", "This class already has the maximum number of takers.");
        }
        if (takes.countByTakerTypeAndTakerRefAndCreatedAtAfter(type, ref, LocalDateTime.now().minusDays(1)) >= dailyLimit) {
            throw new RateLimitedException("Too many classes taken today. Try again tomorrow.");
        }
        return takes.save(TalentClassTake.builder().classId(c.getId()).takerType(type).takerRef(ref).build());
    }

    private void notifyParent(TalentClassTake take) {
        events.publishEvent(new TalentClassEvents.Taken(take.getId(), tokens.issue(take.getClassId())));
    }

    /** Tin nháp điền sẵn môn + khối + khu vực + lịch của lớp. Không có tên / liên hệ phụ huynh, không có ghi chú. */
    private CreateJobPostRequest draftFor(TalentClass c) {
        JobCategory category = jobCategories.findByCode("TUTOR")
                .orElseGet(() -> jobCategories.findByIsActiveTrueOrderByGroupCodeAscSortOrderAsc().stream()
                        .filter(k -> k.getTrack() == JobCategoryTrack.TEACHER).findFirst()
                        .orElseThrow(() -> new BusinessException("No tutor job category is configured.")));
        String subject = TalentClassLabels.subject(c.getSubject());
        String grades = TalentClassLabels.grades(c.getGradeLevels());
        String area = TalentClassLabels.area(c);
        String title = "Gia sư " + subject + (grades.isBlank() ? "" : " " + grades);
        String description = "Lớp từ phụ huynh trên Moov Network.\nMôn: " + subject + "\nKhối: " + grades
                + (area.isBlank() ? "" : "\nKhu vực: " + area);
        return new CreateJobPostRequest(category.getId(), title.length() > 200 ? title.substring(0, 200) : title,
                EmploymentType.PART_TIME, null, null, null, c.getCountry(), c.getProvince(), 1, null, null, null, null,
                null, null, null, description, null, null, null, null,
                List.of(c.getSubject()), TalentTutoringCodes.split(c.getGradeLevels()), null, null, c.isOnline(),
                TalentTutoringCodes.split(c.getScheduleSlots()), null,
                null, null, null, null, null, null, null, null, null);
    }

    // ───────────────────────────── màn của bên nhận ─────────────────────────────

    @Transactional(readOnly = true)
    public List<MyTake> mine(TalentClassTakerType type, Integer ref) {
        return takes.findByTakerTypeAndTakerRefOrderByCreatedAtDesc(type, ref).stream().map(t -> {
            TalentClass c = classes.findById(t.getClassId()).orElse(null);
            if (c == null) return null;
            // Liên hệ chỉ lộ khi phụ huynh đã chọn đúng lượt này.
            ParentContact contact = t.getStatus() == TalentClassTakeStatus.CHOSEN
                    ? new ParentContact(c.getParentName(), c.getParentPhone(), c.getParentEmail()) : null;
            return new MyTake(t.getId(), t.getStatus(), t.getJobPostId(), t.getCreatedAt(), c.getStatus(),
                    TalentClassService.toPublic(c), contact);
        }).filter(java.util.Objects::nonNull).toList();
    }
}
