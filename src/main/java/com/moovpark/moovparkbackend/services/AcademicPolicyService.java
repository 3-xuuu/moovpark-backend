package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.PolicyDto;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.ResolvedPolicy;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AcademicPolicy;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.repositories.AcademicPolicyRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AcademicPolicyService {
    private final AcademicPolicyRepository repository;
    private final PartnerRepository partnerRepository;
    private final CourseRepository courseRepository;
    private final ReportPackRegistry packs;

    @Transactional(readOnly = true)
    public List<PolicyDto> list(Integer rootId) {
        return repository.findByRootTenantIdOrderByScopeAscScopeIdAscVersionDesc(rootId).stream().map(this::dto).toList();
    }

    @Transactional
    public PolicyDto create(Integer rootId, Integer userId, PolicyRequest request) {
        validateScope(rootId, request.scope(), request.scopeId());
        validatePolicy(request.policy());
        return dto(repository.save(AcademicPolicy.builder().rootTenantId(rootId).scope(request.scope())
                .scopeId(request.scopeId()).lineageId(UUID.randomUUID()).version(1).packKey(request.packKey())
                .policy(request.policy().deepCopy()).createdByUserId(userId).build()));
    }

    @Transactional
    public PolicyDto update(Integer rootId, Integer id, PolicyRequest request) {
        AcademicPolicy policy = owned(rootId, id);
        if (policy.getStatus() != FrameworkStatus.DRAFT) throw new BusinessException("POLICY_IMMUTABLE", "Published policies cannot be edited. Create a new version.");
        if (policy.getScope() != request.scope() || !policy.getScopeId().equals(request.scopeId())) {
            throw new BusinessException("POLICY_SCOPE_IMMUTABLE", "Policy scope cannot change between versions.");
        }
        validatePolicy(request.policy());
        policy.setPolicy(request.policy().deepCopy());
        policy.setPackKey(request.packKey());
        return dto(repository.save(policy));
    }

    /**
     * Các khoá chính sách quyết định tiền hoặc quyền lợi dính tiền của phụ huynh (A11-03 / Q19): tín dụng và phí rút lớp, hạn
     * giữ chỗ, giới hạn học thử, học phí theo buổi còn lại, ưu đãi đăng ký sớm, cam kết đầu ra, vắng có trừ buổi, số buổi được nợ.
     * Đổi các khoá này cần chủ trung tâm hoặc kế toán; học vụ chỉ tạo bản nháp đề xuất.
     */
    static final List<String> MONEY_POLICY_PATHS = List.of(
            "/withdrawal", "/tuition", "/guarantee",
            "/registration/seatHoldHours", "/admissions/trialMaxPerLead",
            "/renewal/earlyBirdPercent", "/renewal/earlyBirdDaysBeforeEnd",
            "/attendance/absenceConsumesSession", "/attendance/maxDebtSessions");

    /** Bản công bố của {@code policy} có đổi khoá dính tiền so với bản đang hiệu lực cùng phạm vi không. */
    private boolean changesMoneyKeys(Integer rootId, AcademicPolicy policy) {
        JsonNode before = repository.findFirstByRootTenantIdAndScopeAndScopeIdAndStatusOrderByVersionDesc(
                        rootId, policy.getScope(), policy.getScopeId(), FrameworkStatus.PUBLISHED)
                .map(AcademicPolicy::getPolicy).orElse(null);
        return changesMoneyKeys(before, policy.getPolicy());
    }

    static boolean changesMoneyKeys(JsonNode before, JsonNode after) {
        JsonNode b = before == null ? com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode() : before;
        JsonNode a = after == null ? com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode() : after;
        return MONEY_POLICY_PATHS.stream().anyMatch(path -> !b.at(path).equals(a.at(path)));
    }

    /** Công bố không kiểm quyền dính tiền — dùng cho hệ thống và test; đường API dùng bản có {@code moneyAuthorized}. */
    @Transactional
    public PolicyDto publish(Integer rootId, Integer userId, Integer id) {
        return publish(rootId, userId, id, true);
    }

    /**
     * @param moneyAuthorized người gọi là chủ trung tâm hoặc kế toán; false thì không được công bố bản đổi khoá dính tiền
     */
    @Transactional
    public PolicyDto publish(Integer rootId, Integer userId, Integer id, boolean moneyAuthorized) {
        AcademicPolicy policy = owned(rootId, id);
        if (policy.getStatus() != FrameworkStatus.DRAFT) throw new BusinessException("POLICY_NOT_DRAFT", "Only a draft policy can be published.");
        validatePolicy(policy.getPolicy());
        if (!moneyAuthorized && changesMoneyKeys(rootId, policy)) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException(
                    "Only the center owner or the accountant can publish a change to money-related policy keys; keep it as a proposal.");
        }
        repository.findFirstByRootTenantIdAndScopeAndScopeIdAndStatusOrderByVersionDesc(rootId, policy.getScope(), policy.getScopeId(), FrameworkStatus.PUBLISHED)
                .ifPresent(old -> { old.setStatus(FrameworkStatus.ARCHIVED); repository.save(old); });
        policy.setStatus(FrameworkStatus.PUBLISHED);
        policy.setPublishedAt(LocalDateTime.now());
        policy.setPublishedByUserId(userId);
        return dto(repository.save(policy));
    }

    @Transactional
    public PolicyDto newVersion(Integer rootId, Integer userId, Integer id) {
        AcademicPolicy source = owned(rootId, id);
        int version = repository.findFirstByLineageIdOrderByVersionDesc(source.getLineageId()).map(AcademicPolicy::getVersion).orElse(0) + 1;
        return dto(repository.save(AcademicPolicy.builder().rootTenantId(rootId).scope(source.getScope()).scopeId(source.getScopeId())
                .lineageId(source.getLineageId()).version(version).packKey(source.getPackKey()).policy(source.getPolicy().deepCopy())
                .createdByUserId(userId).build()));
    }

    @Transactional
    public PolicyDto applyPack(Integer rootId, Integer userId, String key) {
        return applyPack(rootId, userId, key, true);
    }

    @Transactional
    public PolicyDto applyPack(Integer rootId, Integer userId, String key, boolean moneyAuthorized) {
        JsonNode pack = packs.get(key);
        JsonNode policy = pack.path("academicPolicy").deepCopy();
        // Cài đặt học bạ của gói (quy trình phát hành, quyền riêng tư) nằm cùng policy để kế thừa gốc → chi nhánh → khoá.
        if (policy instanceof ObjectNode object && pack.path("reportSettings").isObject()) {
            object.set("reportSettings", pack.path("reportSettings").deepCopy());
        }
        PolicyDto draft = create(rootId, userId, new PolicyRequest(AcademicPolicyScope.ROOT, rootId, key, policy));
        return publish(rootId, userId, draft.id(), moneyAuthorized);
    }

    @Transactional(readOnly = true)
    public ResolvedPolicy resolve(Integer rootId, Integer branchId, Integer courseId) {
        ObjectNode merged = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        List<Integer> sources = new ArrayList<>();
        mergePublished(merged, sources, rootId, AcademicPolicyScope.ROOT, rootId);
        if (branchId != null && !branchId.equals(rootId)) mergePublished(merged, sources, rootId, AcademicPolicyScope.BRANCH, branchId);
        if (courseId != null) mergePublished(merged, sources, rootId, AcademicPolicyScope.COURSE, courseId);
        return new ResolvedPolicy(merged, sources);
    }

    public int intValue(Integer rootId, Integer branchId, Integer courseId, String group, String key, int fallback) {
        JsonNode value = resolve(rootId, branchId, courseId).policy().path(group).path(key);
        return value.isIntegralNumber() ? value.asInt() : fallback;
    }

    /** Giá trị chuỗi ở đường dẫn lồng nhau của policy đã resolve; {@code fallback} khi thiếu. */
    public String textValue(Integer rootId, Integer branchId, Integer courseId, String fallback, String... path) {
        JsonNode node = resolve(rootId, branchId, courseId).policy();
        for (String part : path) node = node.path(part);
        return node.isTextual() ? node.asText() : fallback;
    }

    public int nestedIntValue(Integer rootId, Integer branchId, Integer courseId, int fallback, String... path) {
        JsonNode node = resolve(rootId, branchId, courseId).policy();
        for (String part : path) node = node.path(part);
        return node.isIntegralNumber() ? node.asInt() : fallback;
    }

    /** Danh sách chuỗi (bỏ phần tử rỗng) ở {@code group.key} của policy đã resolve; rỗng khi thiếu. */
    public List<String> stringList(Integer rootId, Integer branchId, Integer courseId, String group, String key) {
        JsonNode value = resolve(rootId, branchId, courseId).policy().path(group).path(key);
        List<String> out = new ArrayList<>();
        if (value.isArray()) value.forEach(item -> { if (item.isTextual() && !item.asText().isBlank()) out.add(item.asText().strip()); });
        return out;
    }

    public boolean boolValue(Integer rootId, Integer branchId, Integer courseId, String group, String key, boolean fallback) {
        JsonNode value = resolve(rootId, branchId, courseId).policy().path(group).path(key);
        return value.isBoolean() ? value.asBoolean() : fallback;
    }

    private void mergePublished(ObjectNode target, List<Integer> sources, Integer rootId, AcademicPolicyScope scope, Integer scopeId) {
        repository.findFirstByRootTenantIdAndScopeAndScopeIdAndStatusOrderByVersionDesc(rootId, scope, scopeId, FrameworkStatus.PUBLISHED)
                .ifPresent(policy -> { deepMerge(target, policy.getPolicy()); sources.add(policy.getId()); });
    }

    private static void deepMerge(ObjectNode target, JsonNode override) {
        override.fields().forEachRemaining(entry -> {
            JsonNode current = target.get(entry.getKey());
            if (current instanceof ObjectNode object && entry.getValue().isObject()) deepMerge(object, entry.getValue());
            else target.set(entry.getKey(), entry.getValue().deepCopy());
        });
    }

    private void validateScope(Integer rootId, AcademicPolicyScope scope, Integer scopeId) {
        boolean valid = switch (scope) {
            case ROOT -> rootId.equals(scopeId);
            case BRANCH -> partnerRepository.findById(scopeId).map(p -> rootId.equals(p.getParentId())).orElse(false);
            case COURSE -> courseRepository.findById(scopeId).map(c -> rootId.equals(rootOf(c.getPartnerId()))).orElse(false);
        };
        if (!valid) throw new BusinessException("POLICY_SCOPE_INVALID", "Policy scope is outside this center.");
    }

    private void validatePolicy(JsonNode policy) {
        if (policy == null || !policy.isObject()) throw new BusinessException("POLICY_INVALID", "Policy must be a JSON object.");
        checkNonNegative(policy, "admissions", "placementValidDays", "trialMaxPerLead", "trialWindowDays");
        checkNonNegative(policy, "registration", "seatHoldHours", "waitlistOfferHours");
        checkNonNegative(policy, "freeze", "maxDays", "maxTimes", "noticeDays");
        checkNonNegative(policy, "makeup", "noticeHours", "expiryDays", "maxPerTerm");
        checkNonNegative(policy, "withdrawal", "noticeDays", "creditMinRemainingPercent", "adminFeePercent");
        checkPercent(policy, "withdrawal", "creditMinRemainingPercent", "adminFeePercent");
        checkNonNegative(policy, "attendance", "excusedNoticeHours", "editWindowHours");
        checkNonNegative(policy, "leave", "autoApproveNoticeHours");
        checkNonNegative(policy, "safety", "pickupListRequiredUnderAge");
        checkNonNegative(policy, "privacy", "leaveAttachmentRetentionDays");
        checkNonNegative(policy, "completion", "minAttendancePct", "autoCloseDays");
        checkPercent(policy, "completion", "minAttendancePct");
        checkNonNegative(policy, "renewal", "windowDaysBeforeEnd", "priorityHoldDays", "lowBalanceThreshold",
                "earlyBirdPercent", "earlyBirdDaysBeforeEnd");
        checkPercent(policy, "renewal", "earlyBirdPercent");
        JsonNode leftover = policy.path("completion").path("leftoverRule");
        if (!leftover.isMissingNode() && !List.of("KEEP", "FORFEIT", "CARRY_TO_NEXT").contains(leftover.asText())) {
            throw new BusinessException("POLICY_INVALID", "completion.leftoverRule must be KEEP, FORFEIT or CARRY_TO_NEXT.");
        }
        JsonNode completion = policy.path("completion");
        if (completion.has("requireFinalReport") && !completion.get("requireFinalReport").isBoolean()) {
            throw new BusinessException("POLICY_INVALID", "completion.requireFinalReport must be true or false.");
        }
        JsonNode codes = completion.path("requiredClassificationCodes");
        if (!codes.isMissingNode() && !codes.isNull()) {
            if (!codes.isArray() || codes.size() > 20) {
                throw new BusinessException("POLICY_INVALID", "completion.requiredClassificationCodes must be a list of at most 20 level codes.");
            }
            for (JsonNode code : codes) {
                if (!code.isTextual() || code.asText().isBlank() || code.asText().length() > 40) {
                    throw new BusinessException("POLICY_INVALID", "completion.requiredClassificationCodes must contain non-empty level codes.");
                }
            }
        }
        validateGuarantee(policy.path("guarantee"));
        validateReportSettings(policy.path("reportSettings"));
    }

    /** Cam kết đầu ra của khoá (L4): bật / tắt, ngưỡng điều kiện, hạn nộp kết quả, hạn dùng quyền học lại. */
    private static void validateGuarantee(JsonNode guarantee) {
        if (guarantee.isMissingNode() || guarantee.isNull()) return;
        if (!guarantee.isObject()) throw new BusinessException("POLICY_INVALID", "guarantee must be an object.");
        if (guarantee.has("enabled") && !guarantee.get("enabled").isBoolean()) {
            throw new BusinessException("POLICY_INVALID", "guarantee.enabled must be true or false.");
        }
        checkNonNegative(guarantee, "", "minAttendancePct", "minHomeworkPct", "resultDeadlineMonths", "retakeValidDays");
        for (String key : new String[]{"minAttendancePct", "minHomeworkPct"}) {
            if (guarantee.has(key) && guarantee.get(key).asInt() > 100) {
                throw new BusinessException("POLICY_INVALID", "guarantee." + key + " must be between 0 and 100.");
            }
        }
        JsonNode codes = guarantee.path("requiredClassificationCodes");
        if (!codes.isMissingNode() && !codes.isNull()) {
            if (!codes.isArray() || codes.size() > 20) {
                throw new BusinessException("POLICY_INVALID", "guarantee.requiredClassificationCodes must be a list of at most 20 level codes.");
            }
            for (JsonNode code : codes) {
                if (!code.isTextual() || code.asText().isBlank() || code.asText().length() > 40) {
                    throw new BusinessException("POLICY_INVALID", "guarantee.requiredClassificationCodes must contain non-empty level codes.");
                }
            }
        }
    }

    private static void validateReportSettings(JsonNode settings) {
        if (settings.isMissingNode() || settings.isNull()) return;
        if (!settings.isObject()) throw new BusinessException("POLICY_INVALID", "reportSettings must be an object.");
        JsonNode workflow = settings.path("workflow");
        if (workflow.has("releaseMode")) {
            try { com.moovpark.moovparkbackend.models.enums.ReleaseMode.valueOf(workflow.path("releaseMode").asText()); }
            catch (IllegalArgumentException ex) {
                throw new BusinessException("POLICY_INVALID", "reportSettings.workflow.releaseMode must be ON_APPROVE, SCHEDULED_DATE or MANUAL_BULK.");
            }
        }
        if (workflow.has("approvalSteps") && (!workflow.get("approvalSteps").isIntegralNumber()
                || workflow.get("approvalSteps").asInt() < 0 || workflow.get("approvalSteps").asInt() > 3)) {
            throw new BusinessException("POLICY_INVALID", "reportSettings.workflow.approvalSteps must be between 0 and 3.");
        }
        if (workflow.has("parentAcknowledgement") && !List.of("OFF", "OPTIONAL", "REQUIRED").contains(workflow.path("parentAcknowledgement").asText())) {
            throw new BusinessException("POLICY_INVALID", "reportSettings.workflow.parentAcknowledgement must be OFF, OPTIONAL or REQUIRED.");
        }
        JsonNode privacy = settings.path("privacy");
        if (privacy.has("minClassSize") && (!privacy.get("minClassSize").isIntegralNumber() || privacy.get("minClassSize").asInt() < 0)) {
            throw new BusinessException("POLICY_INVALID", "reportSettings.privacy.minClassSize must be a non-negative integer.");
        }
        for (String flag : new String[]{"showRank", "showClassAverage"}) {
            if (privacy.has(flag) && !privacy.get(flag).isBoolean()) {
                throw new BusinessException("POLICY_INVALID", "reportSettings.privacy." + flag + " must be true or false.");
            }
        }
    }

    private static void checkNonNegative(JsonNode policy, String group, String... keys) {
        JsonNode node = group.isEmpty() ? policy : policy.path(group);
        for (String key : keys) if (node.has(key) && (!node.get(key).isIntegralNumber() || node.get(key).asInt() < 0)) {
            throw new BusinessException("POLICY_INVALID", (group.isEmpty() ? "guarantee" : group) + "." + key + " must be a non-negative integer.");
        }
    }

    private static void checkPercent(JsonNode policy, String group, String... keys) {
        JsonNode node = policy.path(group);
        for (String key : keys) if (node.has(key) && node.get(key).asInt() > 100) {
            throw new BusinessException("POLICY_INVALID", group + "." + key + " must be between 0 and 100.");
        }
    }

    private AcademicPolicy owned(Integer rootId, Integer id) {
        return repository.findById(id).filter(p -> rootId.equals(p.getRootTenantId()))
                .orElseThrow(() -> new ResourceNotFoundException("Academic policy not found."));
    }
    private Integer rootOf(Integer partnerId) { return partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(partnerId); }
    private PolicyDto dto(AcademicPolicy p) { return new PolicyDto(p.getId(), p.getScope(), p.getScopeId(), p.getLineageId(), p.getVersion(), p.getStatus(), p.getPackKey(), p.getPolicy(), p.getPublishedAt()); }
}
