package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.ModerationItem;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.ParentContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Hàng duyệt lớp phụ huynh của admin hệ thống (cùng mẫu {@link TalentModerationService}). Chỉ lớp bị bộ lọc rủi ro gắn cờ vào
 * đây; lớp sạch đã lên bảng tin. Duyệt: PENDING_REVIEW → PUBLISHED. Từ chối: PENDING_REVIEW hoặc PUBLISHED → REJECTED.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentClassModerationService {

    private final TalentClassRepository classes;
    private final TalentClassService classService;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public Page<ModerationItem> list(TalentClassStatus status, Pageable pageable) {
        return classes.findByStatusOrderByCreatedAtAsc(status == null ? TalentClassStatus.PENDING_REVIEW : status, pageable)
                .map(TalentClassModerationService::toItem);
    }

    @Transactional
    public ModerationItem approve(Integer id, Integer reviewerUserId) {
        TalentClass c = classes.findForUpdate(id).orElseThrow(TalentClassService::notFound);
        if (c.getStatus() != TalentClassStatus.PENDING_REVIEW) {
            throw new BusinessException("TALENT_CLASS_NOT_PENDING_REVIEW", "Only classes waiting for review can be approved.");
        }
        // Lớp chờ duyệt quá hạn thì không lên bảng tin nữa.
        if (c.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("TALENT_CLASS_EXPIRED", "This class has expired.");
        }
        c.publish();
        c.setReviewedAt(LocalDateTime.now());
        c.setReviewedBy(reviewerUserId);
        c.setRejectionReason(null);
        classes.save(c);
        events.publishEvent(new TalentClassEvents.Approved(c.getId()));
        log.info("TalentClass approved: id={}, reviewer={}", id, reviewerUserId);
        return toItem(c);
    }

    @Transactional
    public ModerationItem reject(Integer id, String reason, Integer reviewerUserId) {
        if (reason == null || reason.isBlank()) throw new BusinessException("Please enter a rejection reason.");
        TalentClass c = classes.findForUpdate(id).orElseThrow(TalentClassService::notFound);
        if (!TalentClassService.OPEN_STATUSES.contains(c.getStatus())) {
            throw new BusinessException("TALENT_CLASS_NOT_REVIEWABLE", "Only classes in review or published can be rejected.");
        }
        c.setStatus(TalentClassStatus.REJECTED);
        c.setRejectionReason(reason.trim());
        c.setReviewedAt(LocalDateTime.now());
        c.setReviewedBy(reviewerUserId);
        classes.save(c);
        classService.releasePending(c.getId());
        events.publishEvent(new TalentClassEvents.Rejected(c.getId()));
        log.info("TalentClass rejected: id={}, reviewer={}", id, reviewerUserId);
        return toItem(c);
    }

    private static ModerationItem toItem(TalentClass c) {
        return new ModerationItem(c.getId(), c.getSlug(), c.getStatus(), c.getSubject(),
                TalentTutoringCodes.split(c.getGradeLevels()), TalentTutoringCodes.split(c.getScheduleSlots()), c.isOnline(),
                c.getProvince(), c.getDistrict(), c.getFeeAmount(), c.getFeeUnit(), c.getFeeCurrency(), c.getNote(),
                JobPostRiskFilter.fromJson(c.getRiskFlags()), c.getRejectionReason(), c.getCreatedAt(), c.getReviewedAt(),
                new ParentContact(c.getParentName(), c.getParentPhone(), c.getParentEmail()));
    }
}
