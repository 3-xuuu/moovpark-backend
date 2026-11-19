package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.dto.request.TalentParentRequests.Submit;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import org.springframework.context.ApplicationEventPublisher;
import com.moovpark.moovparkbackend.exceptions.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.time.LocalDateTime;

@Service @RequiredArgsConstructor
public class TalentCenterService {
    private final PartnerRepository partners;
    private final TalentParentRequestRepository requests;
    private final JobPostService jobs;
    private final DelegationGuard delegation;
    private final FlexibleAddonService addons;
    private final ApplicationEventPublisher events;

    /** Một yêu cầu phụ huynh cho màn của trung tâm (DTO, không trả entity ra API). */
    public record ParentRequestView(Integer id, String parentName, String parentPhone, String parentEmail, String subject,
                                    String gradeLevel, String schedule, String location, String budget, String note,
                                    String status, Integer jobPostId, LocalDateTime createdAt) {
        static ParentRequestView of(TalentParentRequest r) {
            return new ParentRequestView(r.getId(), r.getParentName(), r.getParentPhone(), r.getParentEmail(), r.getSubject(),
                    r.getGradeLevel(), r.getSchedule(), r.getLocation(), r.getBudget(), r.getNote(), r.getStatus(),
                    r.getJobPostId(), r.getCreatedAt());
        }
    }

    public record Center(Integer id, String slug, String name, String introduction,
                         String avatarUrl, String address, String province, String country, String phone) {
        static Center of(Partner p) { return new Center(p.getId(), p.getSlug(), p.getName(), p.getIntroduction(),
                p.getAvatarUrl(), p.getAddress(), p.getProvince(), p.getCountry(), p.getPhone()); }
    }
    @Transactional(readOnly=true)
    public Page<Center> centers(String q, int page) {
        // Chỉ trung tâm còn add-on Talent: trung tâm không đăng tin được thì phụ huynh gửi yêu cầu tới đó là vô ích (B12).
        var pageable = PageRequest.of(Math.max(0,page),20);
        var entitled = addons.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK);
        if (entitled.isEmpty()) return Page.empty(pageable);
        return partners.findPublicTalentCenters(q.trim(), entitled, pageable).map(Center::of);
    }
    private Partner publicCenter(String slug) {
        return partners.findBySlug(slug).filter(p -> p.getType() == PartnerType.CENTER
                && p.getParentId() == null && p.getStatus() == PartnerStatus.ACTIVATE
                && addons.hasEntitlement(p.getId(), FlexibleAddonCode.TALENT_NETWORK))
                .orElseThrow(() -> new ResourceNotFoundException("Center not found."));
    }
    @Transactional(readOnly=true)
    public Center center(String slug) { return Center.of(publicCenter(slug)); }
    @Transactional
    public void submit(String slug, Submit r) {
        var center = publicCenter(slug);
        var saved = requests.save(TalentParentRequest.builder().partnerId(center.getId()).parentName(r.parentName().trim())
                .parentPhone(r.parentPhone().trim()).parentEmail(r.parentEmail()).subject(r.subject().trim())
                .gradeLevel(r.gradeLevel().trim()).schedule(r.schedule().trim()).location(r.location().trim())
                .budget(r.budget().trim()).note(r.note()).consentedAt(LocalDateTime.now()).build());
        // Báo trung tâm qua email sau commit (TalentParentRequestEmailListener): trước đây yêu cầu nằm im tới khi có người mở màn.
        events.publishEvent(new TalentParentRequestSubmittedEvent(saved.getId()));
    }
    @Transactional(readOnly=true)
    public Page<ParentRequestView> list(Integer partnerId, int page) {
        delegation.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        return requests.findByPartnerIdOrderByCreatedAtDesc(partnerId, PageRequest.of(Math.max(0,page),20))
                .map(ParentRequestView::of);
    }
    private TalentParentRequest pending(Integer id, Integer partnerId) {
        delegation.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        var request = requests.findOwned(id, partnerId).orElseThrow(() -> new ResourceNotFoundException("Request not found."));
        if (!"PENDING".equals(request.getStatus())) throw new BusinessException("Request already processed.");
        return request;
    }
    @Transactional
    public JobPostSummary accept(Integer id, Integer partnerId, CreateJobPostRequest body) {
        var request = pending(id, partnerId);
        var job = jobs.createJobPost(body, partnerId);
        request.setStatus("ACCEPTED"); request.setJobPostId(job.id()); requests.save(request);
        return job;
    }
    @Transactional
    public void reject(Integer id, Integer partnerId) {
        var request = pending(id, partnerId); request.setStatus("REJECTED"); requests.save(request);
    }
}
