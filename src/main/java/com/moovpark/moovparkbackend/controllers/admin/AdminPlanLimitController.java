package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminPlanLimitRequests.UpdatePlanLimitRequest;
import com.moovpark.moovparkbackend.dto.response.AdminPlanLimitResponses.PlanLimitView;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AdminPlanLimitController — CRUD capability quota (plan_limits) cho SYSTEM_ADMIN.
 *
 * WHY tach controller rieng, khong nhet vao AdminPricingController?
 * -> Pricing = tien bac; plan-limits = nang luc (so HS/GV/feature). 2 domain config
 *    doc lap. Tach giup @PreAuthorize + @Tag gon, va khi sau nay them audit/log
 *    rieng cho viec doi quota khong dung cham pricing.
 *
 * QUY UOC limit: -1 = unlimited, 0 = chan, >0 = tran. Doi limit = chi UPDATE bang
 * nay, runtime PlanQuotaValidator doc lai ngay (khong cache) → khong can deploy.
 */
@RestController
@RequestMapping("/api/admin/plan-limits")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Plan Limits", description = "Manage capability quota per plan (SYSTEM_ADMIN only)")
public class AdminPlanLimitController {

    private final SubscriptionPlanRepository planRepository;
    private final PlanLimitRepository planLimitRepository;

    /**
     * Liet ke MOI goi + quota tuong ung (ke ca goi chua co row plan_limits).
     *
     * WHY base tren subscription_plans, khong phai plan_limits.findAll()?
     * -> Validator fail-open: goi co the chua co row limit. Admin van phai THAY
     *    goi do de tao moi. List theo catalog → khong bo sot goi nao.
     * WHY load all limits 1 lan vao Map?
     * -> Tranh N+1: 4-5 goi nhung gom query lam 1, map theo planId in-memory.
     */
    @Operation(summary = "List all plans with their capability quota (incl. unconfigured plans)")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<PlanLimitView>> listLimits() {
        Map<Integer, PlanLimit> byPlanId = planLimitRepository.findAll().stream()
                .collect(Collectors.toMap(PlanLimit::getPlanId, Function.identity()));

        List<PlanLimitView> result = planRepository.findAll().stream()
                .sorted(Comparator.comparingInt(SubscriptionPlan::getSortOrder))
                .map(plan -> {
                    PlanLimit limit = byPlanId.get(plan.getId());
                    return limit == null
                            ? PlanLimitView.unconfigured(plan)
                            : PlanLimitView.of(plan, limit);
                })
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Upsert quota cua 1 goi (PATCH semantics: chi field gui != null moi doi).
     *
     * WHY upsert (tao row neu chua co) thay vi 404?
     * -> Goi chua configured (fail-open) → lan Save dau cua admin chinh la luc
     *    materialize row. Bat admin "tao roi moi sua" la 2 buoc thua.
     */
    @Operation(summary = "Update (upsert) capability quota of a plan")
    @PutMapping("/{planId}")
    @Transactional
    public ResponseEntity<PlanLimitView> updateLimit(
            @PathVariable Integer planId,
            @Valid @RequestBody UpdatePlanLimitRequest request) {

        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + planId));

        // Upsert: chua co row → tao moi voi default (@Builder.Default: max=-1, toggle=true).
        PlanLimit limit = planLimitRepository.findByPlanId(planId)
                .orElseGet(() -> PlanLimit.builder().planId(planId).build());

        // PATCH: null = giu nguyen. Tranh reset cot khi UI chi sua 1 o.
        if (request.maxStudents() != null) limit.setMaxStudents(request.maxStudents());
        if (request.maxTeachers() != null) limit.setMaxTeachers(request.maxTeachers());
        if (request.maxStaff() != null) limit.setMaxStaff(request.maxStaff());
        if (request.maxClasses() != null) limit.setMaxClasses(request.maxClasses());
        if (request.maxPrograms() != null) limit.setMaxPrograms(request.maxPrograms());
        if (request.maxBankAccounts() != null) limit.setMaxBankAccounts(request.maxBankAccounts());
        if (request.maxJobPosts() != null) limit.setMaxJobPosts(request.maxJobPosts());
        if (request.maxUrgentJobPosts() != null) limit.setMaxUrgentJobPosts(request.maxUrgentJobPosts());
        if (request.maxStorageMb() != null) limit.setMaxStorageMb(request.maxStorageMb());
        if (request.attachmentRetentionDays() != null) {
            limit.setAttachmentRetentionDays(request.attachmentRetentionDays() < 0
                    ? null : request.attachmentRetentionDays());
        }
        if (request.allowMoovpass() != null) limit.setAllowMoovpass(request.allowMoovpass());
        if (request.allowEvents() != null) limit.setAllowEvents(request.allowEvents());
        if (request.allowRecruitment() != null) limit.setAllowRecruitment(request.allowRecruitment());
        if (request.allowBanners() != null) limit.setAllowBanners(request.allowBanners());
        if (request.allowNotifications() != null) limit.setAllowNotifications(request.allowNotifications());
        if (request.allowCertificates() != null) limit.setAllowCertificates(request.allowCertificates());
        if (request.allowTenantAcademy() != null) limit.setAllowTenantAcademy(request.allowTenantAcademy());
        if (request.allowAdvancedReports() != null) limit.setAllowAdvancedReports(request.allowAdvancedReports());
        if (request.allowLiveSessions() != null) limit.setAllowLiveSessions(request.allowLiveSessions());
        if (request.allowCustomDomain() != null) limit.setAllowCustomDomain(request.allowCustomDomain());
        if (request.allowAffiliate() != null) limit.setAllowAffiliate(request.allowAffiliate());
        if (request.allowPayroll() != null) limit.setAllowPayroll(request.allowPayroll());
        if (request.allowPoints() != null) limit.setAllowPoints(request.allowPoints());
        limit.setUpdatedAt(LocalDateTime.now());

        PlanLimit saved = planLimitRepository.save(limit);
        log.info("Plan limits updated: planId={}, code={}, students={}, teachers={}, banners={}",
                planId, plan.getCode(), saved.getMaxStudents(), saved.getMaxTeachers(), saved.getAllowBanners());

        return ResponseEntity.ok(PlanLimitView.of(plan, saved));
    }
}
