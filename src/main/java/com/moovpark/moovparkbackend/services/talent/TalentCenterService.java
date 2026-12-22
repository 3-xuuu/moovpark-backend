package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.dto.request.TalentParentRequests.Submit;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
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
    private final TalentPosterAccess posterAccess;
    private final ApplicationEventPublisher events;
    private final JobPostRepository jobPosts;

    /**
     * Một yêu cầu phụ huynh cho màn của trung tâm (DTO, không trả entity ra API). SĐT và email chỉ có đủ sau khi trung tâm
     * chấp nhận: màn hình hứa với phụ huynh như vậy, nên phải che ở đây, che ở giao diện thì dữ liệu vẫn nằm trong response.
     */
    public record ParentRequestView(Integer id, String parentName, String parentPhone, String parentEmail, String subject,
                                    String gradeLevel, String schedule, String location, String budget, String note,
                                    String status, Integer jobPostId, LocalDateTime createdAt) {
        static ParentRequestView of(TalentParentRequest r) {
            boolean accepted = "ACCEPTED".equals(r.getStatus());
            return new ParentRequestView(r.getId(), r.getParentName(),
                    accepted ? r.getParentPhone() : maskPhone(r.getParentPhone()), accepted ? r.getParentEmail() : null, r.getSubject(),
                    r.getGradeLevel(), r.getSchedule(), r.getLocation(), r.getBudget(), r.getNote(), r.getStatus(),
                    r.getJobPostId(), r.getCreatedAt());
        }

        /**
         * Chỉ để lộ 3 số cuối: thêm cả đầu số thì chỉ còn 1.000 khả năng, dò ra được mà không cần chấp nhận yêu cầu.
         * Vẫn là chuỗi dài (không null): web bản cũ cắt chuỗi này, trả null sẽ làm hỏng màn khi backend lên trước.
         */
        static String maskPhone(String phone) {
            String p = phone == null ? "" : phone.trim();
            return p.length() < 9 ? "•••" : "••• ••• " + p.substring(p.length() - 3);
        }
    }

    /** Trả cho khách chưa đăng nhập: KHÔNG có SĐT trung tâm (TALENT_PLAN HOLE-1, như PublicJobDetail). */
    public record Center(Integer id, String slug, String name, String introduction,
                         String avatarUrl, String address, String province, String country,
                         /** Huy hiệu "Đã xác minh": chỉ khi admin đã duyệt giấy phép (verifiedAt). */
                         boolean verified,
                         /** Khách đang dùng MoovOS. Không phải xác minh giấy phép, web hiện nhãn riêng. */
                         boolean moovOs, TalentOrgType orgType,
                         /** Số tin đang tuyển (PUBLISHED, chưa hết hạn) của trung tâm và chi nhánh. */
                         long jobCount) {
    }
    private Center toCenter(Partner p) {
        return new Center(p.getId(), TalentUrls.centerSlug(p), p.getName(), p.getIntroduction(),
                p.getAvatarUrl(), p.getAddress(), p.getProvince(), p.getCountry(),
                p.getVerifiedAt() != null, !posterAccess.usesLiteRules(p), p.getOrgType(),
                jobPosts.countPublicJobs(p.getId(), LocalDateTime.now()));
    }
    @Transactional(readOnly=true)
    public Page<Center> centers(String q, int page) {
        // Chỉ trung tâm còn add-on Talent: trung tâm không đăng tin được thì phụ huynh gửi yêu cầu tới đó là vô ích (B12).
        // Tổ chức Talent Lite đang hoạt động cũng đăng tin được nên cũng hiện (TalentPosterAccess).
        var pageable = PageRequest.of(Math.max(0,page),20);
        var entitled = posterAccess.publicPosterRootIds();
        if (entitled.isEmpty()) return Page.empty(pageable);
        return partners.findPublicTalentCenters(q.trim(), entitled, pageable).map(this::toCenter);
    }
    /** {@code ref} là slug tenant hoặc id số (URL mới /centers/{slug}-{id} tra theo id). */
    private Partner publicCenter(String ref) {
        var found = ref.matches("\\d{1,9}") ? partners.findById(Integer.valueOf(ref)) : partners.findBySlug(ref);
        return found.filter(p -> p.getType() == PartnerType.CENTER
                && p.getParentId() == null && p.getStatus() == PartnerStatus.ACTIVATE
                && posterAccess.canRecruit(p))
                .orElseThrow(() -> new ResourceNotFoundException("Center not found."));
    }
    @Transactional(readOnly=true)
    public Center center(String ref) { return toCenter(publicCenter(ref)); }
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
