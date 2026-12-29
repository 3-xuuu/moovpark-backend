package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Enforce capability quota theo goi (plan_limits) — single source of truth
 * cho moi rang buoc "tao moi" tren BE.
 *
 * WHY tap trung 1 component thay vi rai `if plan == trial` khap service?
 * -> 1. DRY: cong thuc resolve plan + dem usage + so sanh limit giong nhau cho
 *       moi resource. Tach ra -> service create chi goi 1 dong.
 *    2. Chan ly o BE: FE co the bypass -> quota la rang buoc nghiep vu + doanh
 *       thu, KHONG tin client.
 *    3. Doi limit (vd promo "Trial 200 HS") chi sua DB plan_limits, khong dong code.
 *
 * SCOPING: quota tinh theo TENANT ROOT (Center/Complex), gom ca zone con —
 * khop cach Student/Teacher luu rootTenantId va cac list query "OR parentId".
 * Cac goi co limit huu han (Trial/Professional) deu single-center nen scoping
 * nay chinh xac tuyet doi; Plus/Enterprise = unlimited nen khong dem.
 *
 * FAIL-OPEN: thieu row plan_limits -> CHO PHEP (log warn) thay vi chan. Quota
 * thieu config khong duoc lam te liet toan bo create flow (khac payment:
 * fail-closed). Seed migration dam bao 4 goi luon co row.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlanQuotaValidator {

    private final PartnerRepository partnerRepository;
    private final PlanLimitRepository planLimitRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final StaffRepository staffRepository;
    private final ClassRepository classRepository;
    private final AcademicProgramRepository programRepository;
    private final MessageRepository messageRepository;
    private final AttachmentRepository attachmentRepository;
    private final TenantStorageObjectRepository tenantStorageObjectRepository;
    private final JobPostRepository jobPostRepository;

    /**
     * Chan tao moi 1 resource neu da cham tran cua goi.
     *
     * @param callerPartnerId partnerId tu JWT (co the la zone con -> tu resolve len root).
     * @throws BusinessException neu vuot quota (mapped 4xx qua @RestControllerAdvice).
     */
    public void assertCanAdd(QuotaResource resource, Integer callerPartnerId) {
        lockIfLimited(resource, callerPartnerId);
        ResolvedQuota q = resolve(resource, callerPartnerId);
        if (q.exceeded()) {
            throw new BusinessException(q.buildMessage());
        }
    }

    /**
     * Khoá theo (tenant, resource) tới hết giao dịch của lượt tạo: hai lượt song song không cùng đếm ra "còn chỗ".
     * Gói không giới hạn thì không khoá. Chỉ có tác dụng khi người gọi đang ở trong một giao dịch.
     */
    private void lockIfLimited(QuotaResource resource, Integer callerPartnerId) {
        PlanContext ctx = loadContext(callerPartnerId);
        if (ctx.limit() == null
                || PlanLimit.isUnlimited(effectiveLimit(resource, resource.limitOf(ctx.limit()), ctx.root()))) {
            return;
        }
        planLimitRepository.lockQuota("plan-quota:" + resource.name(), ctx.rootId());
    }

    /**
     * Kiểm tra chính xác theo byte trước khi upload. {@code replacedBytes} dùng
     * khi thay file để phần dung lượng cũ không bị tính hai lần.
     */
    public void assertCanStoreBytes(Integer callerPartnerId, long incomingBytes, long replacedBytes) {
        PlanContext ctx = loadContext(callerPartnerId);
        if (ctx.limit() == null) return; // fail-open giống resolve()

        int limitMb = QuotaResource.ATTACHMENT_STORAGE_MB.limitOf(ctx.limit());
        if (PlanLimit.isUnlimited(limitMb)) return;

        long currentBytes = currentStorageBytes(ctx.rootId());
        long retainedBytes = Math.max(0L, currentBytes - Math.max(0L, replacedBytes));
        long projectedBytes = retainedBytes + Math.max(0L, incomingBytes);
        long limitBytes = (long) limitMb * 1024L * 1024L;
        if (projectedBytes > limitBytes) {
            throw new BusinessException(
                    "Plan %s allows at most %d MB of storage. This file would exceed the storage limit. Please delete some files or upgrade your plan."
                            .formatted(ctx.planDisplayName(), limitMb));
        }
    }

    /**
     * Chan dung 1 tinh nang neu goi khong duoc phep (boolean gate).
     *
     * @throws BusinessException neu feature bi tat cho goi hien tai.
     */
    public void assertFeatureAllowed(PlanFeature feature, Integer callerPartnerId) {
        PlanContext ctx = loadContext(callerPartnerId);
        if (!isAllowed(feature, ctx, callerPartnerId)) {
            throw new BusinessException(
                    "Plan %s does not support the %s feature. Please upgrade your plan to use it."
                            .formatted(ctx.planDisplayName(), feature.label()));
        }
    }

    /**
     * Cung phep thu voi {@link #assertFeatureAllowed} nhung tra boolean thay vi nem loi.
     *
     * <p>WHY can ban nay: luong TU DONG (vd cap the kem hoc phi) chay chung transaction voi
     * nghiep vu chinh. Goi khong co tinh nang thi chi nen BO QUA buoc phu — nem loi o do se
     * rollback luon ca nghiep vu chinh (xac nhan hoc phi).</p>
     */
    public boolean isFeatureAllowed(PlanFeature feature, Integer callerPartnerId) {
        return isAllowed(feature, loadContext(callerPartnerId), callerPartnerId);
    }

    private boolean isAllowed(PlanFeature feature, PlanContext ctx, Integer callerPartnerId) {
        if (ctx.limit() == null) {
            // Fail-open: thieu config -> cho phep.
            log.warn("No plan_limits row for plan={} — feature {} allowed by default (partnerId={})",
                    ctx.planDisplayName(), feature, callerPartnerId);
            return true;
        }
        return feature.allowedIn(ctx.limit());
    }

    /**
     * Resolve trang thai quota (limit + usage hien tai) cho 1 resource.
     * Public de luong batch (vd import Excel) lay headroom 1 lan roi tu kiem soat.
     */
    public ResolvedQuota resolve(QuotaResource resource, Integer callerPartnerId) {
        PlanContext ctx = loadContext(callerPartnerId);
        if (ctx.limit() == null) {
            // Fail-open: thieu config -> coi nhu unlimited.
            log.warn("No plan_limits row for plan={} (rootPartnerId={}) — quota check skipped",
                    ctx.planDisplayName(), ctx.rootId());
            return new ResolvedQuota(resource, ctx.planDisplayName(), -1, 0);
        }
        int limit = effectiveLimit(resource, resource.limitOf(ctx.limit()), ctx.root());
        long current = PlanLimit.isUnlimited(limit) ? 0 : currentUsage(resource, ctx.rootId(), ctx.root());
        return new ResolvedQuota(resource, ctx.planDisplayName(), limit, current);
    }

    /**
     * Trần thực tế của 1 resource. STUDENT metered (-2) → tính động theo partner:
     *   (partnerQuota + extraStudentBlocks) × 500.
     * partnerQuota null → coi như 1 (1 center gồm sẵn 500 HS). Các resource khác giữ raw.
     */
    private int effectiveLimit(QuotaResource resource, int rawLimit, Partner root) {
        if (resource == QuotaResource.STUDENT && PlanLimit.isMeteredByPartner(rawLimit)) {
            int partners = root.getPartnerQuota() != null ? root.getPartnerQuota() : 1;
            int blocks = root.getExtraStudentBlocks() != null ? root.getExtraStudentBlocks() : 0;
            return (partners + blocks) * PlanPricing.STUDENTS_PER_BLOCK;
        }
        return rawLimit;
    }

    /**
     * Tai context goi: resolve tenant root + plan + plan_limits row (1 lan).
     * Dung chung cho ca quota (resolve) lan feature gate (assertFeatureAllowed) — DRY.
     *
     * Root tenant: zone con -> parent; root -> chinh no. (Khop resolveRootTenantId
     * trong StudentServiceImpl/StudentImportServiceImpl — an toan cho moi PartnerType.)
     */
    private PlanContext loadContext(Integer callerPartnerId) {
        Partner caller = partnerRepository.findById(callerPartnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + callerPartnerId));

        Integer rootId = caller.getParentId() != null ? caller.getParentId() : caller.getId();
        Partner root = rootId.equals(caller.getId())
                ? caller
                : partnerRepository.findById(rootId).orElse(caller);

        PlanType plan = PlanType.fromDisplayName(root.getPlanName());
        PlanLimit limit = planLimitRepository.findByPlanCode(plan.code()).orElse(null);
        return new PlanContext(plan.getDisplayName(), rootId, root, limit);
    }

    /** Context resolve 1 lan/check — planDisplayName + root + limit (null neu thieu config). */
    private record PlanContext(String planDisplayName, Integer rootId, Partner root, PlanLimit limit) {}

    /**
     * Số ngày giữ đính kèm chat của gói {@code root} đang dùng — cho AttachmentRetentionJob.
     * NULL = giữ vĩnh viễn (không tự xoá) HOẶC thiếu config plan_limits (fail-open,
     * giống mọi resolve() khác trong class này).
     */
    public Integer resolveAttachmentRetentionDays(Partner root) {
        PlanType plan = PlanType.fromDisplayName(root.getPlanName());
        return planLimitRepository.findByPlanCode(plan.code())
                .map(PlanLimit::getAttachmentRetentionDays)
                .orElse(null);
    }

    /**
     * Snapshot TOAN BO quota + feature cho 1 partner — phuc vu endpoint
     * /plan-usage de FE mirror (disable nut + badge gioi han).
     *
     * WHY 1 method thay vi goi resolve() x6 + feature x3?
     * -> Moi resolve() load lai partner+root+plan_limits. Snapshot load context
     *    DUNG 1 LAN roi tinh het -> tiet kiem ~8 query thua moi page load.
     */
    public QuotaSnapshot snapshot(Integer callerPartnerId) {
        PlanContext ctx = loadContext(callerPartnerId);

        java.util.Map<QuotaResource, ResolvedQuota> quotas = new java.util.EnumMap<>(QuotaResource.class);
        for (QuotaResource r : QuotaResource.values()) {
            if (ctx.limit() == null) {
                quotas.put(r, new ResolvedQuota(r, ctx.planDisplayName(), -1, 0));
                continue;
            }
            int limit = effectiveLimit(r, r.limitOf(ctx.limit()), ctx.root());
            long current = PlanLimit.isUnlimited(limit) ? 0 : currentUsage(r, ctx.rootId(), ctx.root());
            quotas.put(r, new ResolvedQuota(r, ctx.planDisplayName(), limit, current));
        }

        java.util.Map<PlanFeature, Boolean> features = new java.util.EnumMap<>(PlanFeature.class);
        for (PlanFeature f : PlanFeature.values()) {
            features.put(f, ctx.limit() == null || f.allowedIn(ctx.limit()));
        }

        int branchLimit = branchLimit(ctx.root());
        long branchCount = PlanLimit.isUnlimited(branchLimit) ? 0 : partnerRepository.countByParentId(ctx.rootId());

        return new QuotaSnapshot(ctx.planDisplayName(), quotas, features, branchLimit, branchCount);
    }

    /**
     * Downgrade guard: usage (per resource label) that exceeds the limits of {@code target}.
     * Fail-open when plan_limits is missing, like every other check here.
     */
    public java.util.List<String> downgradeBlockers(Integer callerPartnerId, PlanType target) {
        PlanContext ctx = loadContext(callerPartnerId);
        PlanLimit targetLimit = planLimitRepository.findByPlanCode(target.code()).orElse(null);
        if (targetLimit == null) return java.util.List.of();

        java.util.Map<String, Long> usage = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> limits = new java.util.LinkedHashMap<>();
        for (QuotaResource r : QuotaResource.values()) {
            int limit = effectiveLimit(r, r.limitOf(targetLimit), ctx.root());
            if (PlanLimit.isUnlimited(limit)) continue;
            usage.put(r.label(), currentUsage(r, ctx.rootId(), ctx.root()));
            limits.put(r.label(), limit);
        }
        java.util.List<String> blockers = new java.util.ArrayList<>(
                com.moovpark.moovparkbackend.services.subscription.PlanChangePolicy
                        .downgradeBlockers(usage, limits));
        int branchLimit = branchLimit(ctx.root());
        if (!PlanLimit.isUnlimited(branchLimit)) {
            long branches = partnerRepository.countByParentId(ctx.rootId());
            if (branches > branchLimit) blockers.add("branches (" + branches + "/" + branchLimit + ")");
        }
        return blockers;
    }

    /**
     * Số chi nhánh con tối đa của root (-1 = không giới hạn). Mirror check trong
     * PartnerServiceImpl.addSubPartner: chỉ CENTER mua gói (Trial/Pro/Plus) bị giới hạn bởi
     * partnerQuota; COMPLEX và CENTER Hyper License không giới hạn. partnerQuota null → 0
     * (addSubPartner cũng chặn trường hợp này).
     */
    private static int branchLimit(Partner root) {
        boolean limited = root.getType() == PartnerType.CENTER
                && PlanType.fromDisplayName(root.getPlanName()) != PlanType.HYPER_LICENSE;
        if (!limited) return -1;
        return root.getPartnerQuota() == null ? 0 : root.getPartnerQuota();
    }

    /** Toan bo trang thai quota + feature cua 1 partner tai 1 thoi diem. */
    public record QuotaSnapshot(
            String planDisplayName,
            java.util.Map<QuotaResource, ResolvedQuota> quotas,
            java.util.Map<PlanFeature, Boolean> features,
            /** Chi nhánh con: tách khỏi QuotaResource vì trần nằm trên Partner, không ở plan_limits. */
            int branchLimit,
            long branchCount) {

        public QuotaSnapshot(String planDisplayName,
                             java.util.Map<QuotaResource, ResolvedQuota> quotas,
                             java.util.Map<PlanFeature, Boolean> features) {
            this(planDisplayName, quotas, features, -1, 0);
        }

        public ResolvedQuota quota(QuotaResource resource) {
            return quotas.get(resource);
        }

        public boolean feature(PlanFeature f) {
            return Boolean.TRUE.equals(features.get(f));
        }
    }

    /** Usage hien tai cua 1 resource trong pham vi tenant root. */
    private long currentUsage(QuotaResource resource, Integer rootId, Partner root) {
        return switch (resource) {
            case STUDENT -> studentRepository.countByRootTenantIdAndStatus(rootId, StudentStatus.CURRENTLY_STUDYING);
            case TEACHER -> teacherRepository.countByRootTenantId(rootId);
            case STAFF -> staffRepository.countByRootScope(rootId);
            case CLASS -> classRepository.countByRootScope(rootId);
            case PROGRAM -> programRepository.countByRootScope(rootId);
            case BANK_ACCOUNT -> bankAccountUsage(rootId, root);
            case ATTACHMENT_STORAGE_MB -> currentStorageBytes(rootId) / 1024 / 1024;
            // Chỉ đếm PUBLISHED — DRAFT được soạn thoải mái, trần chỉ chặn lúc BẤM ĐĂNG
            // (xem JobPostServiceImpl.publishJobPost).
            case JOB_POST -> jobPostRepository.countInRootScopeByStatus(rootId, JobPostStatus.PUBLISHED);
            case JOB_POST_URGENT -> jobPostRepository.countUrgentInRootScopeByStatus(rootId, JobPostStatus.PUBLISHED);
        };
    }

    /** Chat và mọi file bài học do tenant sở hữu dùng chung một quỹ dung lượng. */
    private long currentStorageBytes(Integer rootId) {
        long chatBytes = messageRepository.sumAttachmentBytesByRootScope(rootId);
        long academicBytes = attachmentRepository.sumAcademicLessonBytesByRootScope(
                AttachableType.LESSON, rootId);
        long academyBytes = attachmentRepository.sumTenantAcademyLessonBytesByRootScope(
                AttachableType.ACADEMY_LESSON, rootId);
        long genericUploadBytes = tenantStorageObjectRepository.sumBytesByRootTenantId(rootId);
        return chatBytes + academicBytes + academyBytes + genericUploadBytes;
    }

    /** Bank-account quota is shared by the root and all direct branches. */
    private long bankAccountUsage(Integer rootId, Partner root) {
        long rootCount = root.getBankAccounts() == null ? 0 : root.getBankAccounts().size();
        long branchCount = partnerRepository.findByParentId(rootId).stream()
                .mapToLong(p -> p.getBankAccounts() == null ? 0 : p.getBankAccounts().size())
                .sum();
        return rootCount + branchCount;
    }

    /**
     * Snapshot quota cho 1 resource tai 1 thoi diem.
     * @param limit -1 = unlimited; current = so luong dang dung.
     */
    public record ResolvedQuota(QuotaResource resource, String planDisplayName, int limit, long current) {

        public boolean unlimited() {
            return PlanLimit.isUnlimited(limit);
        }

        public boolean exceeded() {
            return !unlimited() && current >= limit;
        }

        /** So slot con lai; unlimited -> Integer.MAX_VALUE (an toan cho vong lap import). */
        public int remaining() {
            return unlimited() ? Integer.MAX_VALUE : (int) Math.max(0, limit - current);
        }

        /** Message loi than thien, phan biet truong hop limit=0 (khong ho tro). */
        public String buildMessage() {
            if (limit == 0) {
                return "Plan %s does not support %s. Please upgrade your plan to use it."
                        .formatted(planDisplayName, resource.label());
            }
            return "Plan %s allows at most %d %s (currently %d). Please upgrade your plan to add more."
                    .formatted(planDisplayName, limit, resource.label(), current);
        }
    }
}
