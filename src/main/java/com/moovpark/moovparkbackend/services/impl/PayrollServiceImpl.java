package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.BranchProposalRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AllowanceLine;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.UpdateItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetWorkUnitsRequest;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.AllowanceView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollOverview;
import com.moovpark.moovparkbackend.models.CompensationAllowance;
import com.moovpark.moovparkbackend.repositories.CompensationAllowanceRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.DeductionRuleRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.PayoutRequest;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleSuggestion;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.AuditView;
import com.moovpark.moovparkbackend.models.PayrollAudit;
import com.moovpark.moovparkbackend.models.PayrollDeductionRule;
import com.moovpark.moovparkbackend.models.PayrollPayout;
import com.moovpark.moovparkbackend.models.enums.PayrollPayType;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PayrollAuditRepository;
import com.moovpark.moovparkbackend.repositories.PayrollDeductionRuleRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPayoutRepository;
import java.math.RoundingMode;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Objects;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.CompensationView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.ItemView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodDetail;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodSummary;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.Payslip;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.StaffRow;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchProposalView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollStaff;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyPeriod;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.BranchPayrollProposal;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import com.moovpark.moovparkbackend.repositories.StaffCompensationRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.BranchPayrollProposalRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.PayrollService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.RenewalCommissionService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.utils.PayrollI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

/**
 * Payroll P1 — xem WHY thiết kế "sổ cái, không phải bảng tính" ở
 * V20260811_03__create_payroll.sql và {@link PayrollService}.
 */
@Service
@RequiredArgsConstructor
public class PayrollServiceImpl implements PayrollService {

    private final StaffCompensationRepository compensationRepository;
    private final PayrollPeriodRepository periodRepository;
    private final PayrollItemRepository itemRepository;
    private final StaffRepository staffRepository;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;
    private final PdfRenderSupport pdfRenderSupport;
    private final BranchPayrollProposalRepository proposalRepository;
    private final DelegationGuard delegationGuard;
    private final RenewalCommissionService renewalCommissionService;
    private final CompensationAllowanceRepository allowanceRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final PayrollPayoutRepository payoutRepository;
    private final PayrollDeductionRuleRepository ruleRepository;
    private final PayrollAuditRepository auditRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator quotaValidator;

    @Override
    @Transactional
    public BranchProposalView submitBranchProposal(User caller, BranchProposalRequest request) {
        CallerContext ctx = requireBranchPayrollPreparer(caller);
        if (request.itemType() == PayrollItemType.BASE) throw new BusinessException("Branch cannot propose base salary changes.");
        Staff staff = staffRepository.findById(request.staffId())
                .filter(s -> ctx.partnerId().equals(s.getPartnerId()))
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found in this branch."));
        LocalDate period = parsePeriod(request.period());
        BranchPayrollProposal saved = proposalRepository.save(BranchPayrollProposal.builder()
                .rootPartnerId(ctx.rootId()).branchId(ctx.partnerId()).staffId(staff.getId())
                .period(period).itemType(request.itemType()).amount(request.amount())
                .label(request.label()).note(request.note()).createdBy(caller.getId()).build());
        return toProposalView(saved, ctx.partnerName(), staff.getFullName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchProposalView> myBranchProposals(User caller) {
        CallerContext ctx = requireBranchPayrollPreparer(caller);
        return proposalRepository.findByBranchIdOrderByCreatedAtDesc(ctx.partnerId()).stream()
                .map(p -> toProposalView(p, ctx.partnerName(), staffRepository.findById(p.getStaffId()).map(Staff::getFullName).orElse(null)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchProposalView> pendingBranchProposals(User caller) {
        CallerContext ctx = requireManager(caller);
        return proposalRepository.findByRootPartnerIdAndStatusOrderByCreatedAtAsc(ctx.rootId(), "PENDING").stream()
                .map(p -> toProposalView(p,
                        partnerRepository.findById(p.getBranchId()).map(Partner::getName).orElse(null),
                        staffRepository.findById(p.getStaffId()).map(Staff::getFullName).orElse(null)))
                .toList();
    }

    @Override
    @Transactional
    public void reviewBranchProposal(User caller, Integer proposalId, boolean approve) {
        CallerContext ctx = requireManager(caller);
        BranchPayrollProposal proposal = proposalRepository.findForReview(proposalId)
                .filter(p -> ctx.rootId().equals(p.getRootPartnerId()) && "PENDING".equals(p.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Pending payroll proposal not found."));
        if (approve) {
            PayrollPeriod period = periodRepository.findByPartnerIdAndPeriod(ctx.rootId(), proposal.getPeriod())
                    .orElseThrow(() -> new BusinessException("Generate the payroll period before approving this proposal."));
            if (period.getStatus() != PayrollPeriodStatus.DRAFT) throw new BusinessException("Payroll period is no longer DRAFT.");
            // Đề xuất từ chi nhánh chỉ nhắm nhân sự (branchPayrollStaff chỉ liệt kê Staff) —
            // ghi trường minh thay vì dựa vào default của builder.
            itemRepository.save(PayrollItem.builder().periodId(period.getId()).partnerId(ctx.rootId())
                    .staffId(proposal.getStaffId()).subjectType(PayrollSubjectType.STAFF)
                    .itemType(proposal.getItemType()).amount(proposal.getAmount())
                    .currency(period.getCurrency()).label(proposal.getLabel()).note(proposal.getNote())
                    .sourceType("BRANCH_PROPOSAL").sourceRefId(proposal.getId().longValue()).createdBy(caller.getId()).build());
            recomputeTotals(period);
            proposal.setStatus("APPROVED");
        } else proposal.setStatus("REJECTED");
        proposal.setReviewedBy(caller.getId());
        proposal.setReviewedAt(LocalDateTime.now());
        proposalRepository.save(proposal);
    }

    private BranchProposalView toProposalView(BranchPayrollProposal p, String branchName, String staffName) {
        return new BranchProposalView(p.getId(), p.getBranchId(), branchName, p.getStaffId(), staffName,
                p.getPeriod(), p.getItemType(), p.getAmount(), p.getLabel(), p.getNote(), p.getStatus(), p.getCreatedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchPayrollStaff> branchPayrollStaff(User caller) {
        CallerContext ctx = requireBranchPayrollPreparer(caller);
        return staffRepository.findActiveWithUserByPartnerId(ctx.partnerId()).stream()
                .map(s -> new BranchPayrollStaff(s.getId(), s.getFullName())).toList();
    }

    /** Branch owner or branch ACCOUNTANT, provided the root delegated payroll preparation. */
    private CallerContext requireBranchPayrollPreparer(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        boolean allowed = ctx.isBranchOwner()
                || (!ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT);
        if (!allowed) {
            throw new ForbiddenException("Only the branch owner or branch accountant can prepare branch payroll.");
        }
        delegationGuard.assertDelegated(ctx.partnerId(), DelegatedCapability.PREPARE_BRANCH_PAYROLL);
        return ctx;
    }

    // ─────────────────────── Chủ thể nhận lương (Staff | Teacher) ───────────────────────

    /**
     * Nhân sự và giáo viên gộp về một hình dạng để phần còn lại của bảng lương
     * không phải rẽ nhánh ở mọi bước.
     *
     * <p>WHY tồn tại lớp này thay vì cho payroll biết hai entity: {@code Staff}
     * neo vào {@code partner_id} (có thể là chi nhánh) còn {@code Teacher} neo
     * vào {@code root_tenant_id} — hai cách xác định tenant khác nhau. Trộn hai
     * quy tắc đó vào từng phương thức nghiệp vụ là cách chắc chắn nhất để một
     * nhánh nào đó quên kiểm tra tenant.</p>
     *
     * @param rootId chỉ có nghĩa với TEACHER; STAFF xác định phạm vi qua
     *               {@code staffRepository.findByIdAndRootScopeWithUser}.
     */
    private record Subject(PayrollSubjectType type, Integer id, String name, String position,
                           String email, String phone, Integer rootId, Integer branchId, boolean active) {}

    /**
     * Trạng thái kỳ mà người nhận lương được phép xem phiếu của chính mình.
     *
     * <p>WHY không có DRAFT/LOCKED: DRAFT là số đang nhập dở, LOCKED là số chờ
     * chủ trường duyệt chi. Cho xem sớm nghĩa là nhân sự đọc được con số có thể
     * còn đổi — mọi khiếu nại sau đó đều dựa trên chứng từ chưa có hiệu lực.</p>
     */
    private static final Set<PayrollPeriodStatus> SELF_VISIBLE_STATUSES =
            EnumSet.of(PayrollPeriodStatus.APPROVED, PayrollPeriodStatus.PAID);

    private static Subject toSubject(Staff s) {
        return new Subject(PayrollSubjectType.STAFF, s.getId(), s.getFullName(), s.getPosition(),
                s.getEmail(), s.getPhone(), null, s.getPartnerId(), s.isActive());
    }

    private static Subject toSubject(Teacher t) {
        // Giáo viên không có cột "chức danh"; chuyên môn là thứ gần nghĩa nhất và
        // là thứ người nhận phiếu mong thấy ở ô đó.
        return new Subject(PayrollSubjectType.TEACHER, t.getId(), t.getFullName(), t.getAreaOfExpertise(),
                t.getEmail(), t.getPhoneNumber(), t.getRootTenantId(), t.getRootTenantId(), t.isActive());
    }

    /** null = STAFF — giữ tương thích với client phát hành trước khi có giáo viên. */
    private static PayrollSubjectType subjectTypeOrStaff(PayrollSubjectType type) {
        return type == null ? PayrollSubjectType.STAFF : type;
    }

    /** Chủ thể phải nằm trong cây tenant của {@code rootId}, nếu không coi như không tồn tại. */
    private Subject requireSubject(PayrollSubjectType type, Integer id, Integer rootId) {
        if (subjectTypeOrStaff(type) == PayrollSubjectType.TEACHER) {
            return teacherRepository.findByIdAndRootTenantId(id, rootId)
                    .map(PayrollServiceImpl::toSubject)
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found: " + id));
        }
        return staffRepository.findByIdAndRootScopeWithUser(id, rootId)
                .map(PayrollServiceImpl::toSubject)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + id));
    }

    /**
     * Chủ thể ứng với tài khoản đang đăng nhập.
     *
     * <p>WHY thử Staff trước: một người vừa có hồ sơ nhân sự vừa có hồ sơ giáo
     * viên thì hợp đồng lương của họ được ký ở hồ sơ nhân sự (đó là nơi trung
     * tâm quản lý lương). Thứ tự cố định để phiếu lương không đổi chủ thể giữa
     * hai lần gọi.</p>
     */
    private Subject resolveSelf(User caller) {
        return findSelf(caller).orElseThrow(() -> new ForbiddenException(
                "Only staff or teachers belonging to a center can view their payslips."));
    }

    /** Empty khi tài khoản không phải nhân sự/giáo viên (vd chủ trường) — KHÔNG phải lỗi. */
    private Optional<Subject> findSelf(User caller) {
        Optional<Subject> asStaff = staffRepository.findByUserId(caller.getId()).map(PayrollServiceImpl::toSubject);
        if (asStaff.isPresent()) return asStaff;
        return teacherRepository.findByUserId(caller.getId())
                .filter(t -> t.getRootTenantId() != null)
                .map(PayrollServiceImpl::toSubject);
    }

    /** Chủ thể có thuộc cây tenant đã trả lương kỳ này không. */
    private boolean belongsToRoot(Subject subject, Integer rootId) {
        if (subject.type() == PayrollSubjectType.TEACHER) {
            return rootId.equals(subject.rootId());
        }
        return staffRepository.findByIdAndRootScopeWithUser(subject.id(), rootId).isPresent();
    }

    /** Mọi chủ thể ĐANG HOẠT ĐỘNG của một root — nguồn sinh dòng BASE khi tạo kỳ. */
    private List<Subject> activeSubjects(Integer rootId) {
        return allSubjects(rootId).stream().filter(Subject::active).toList();
    }

    /**
     * Mọi chủ thể của root, KỂ CẢ người đã nghỉ — dùng cho mọi chỗ TRA TÊN.
     *
     * <p>WHY không dùng chung danh sách active: nghỉ việc không xóa tiền đã ghi. Bảng
     * lương tháng trước và hợp đồng đã đóng vẫn phải hiện đúng tên người nhận; lọc
     * active ở đây sẽ biến họ thành "(đã xoá)" ngay ngày họ rời trung tâm.</p>
     */
    private List<Subject> allSubjects(Integer rootId) {
        List<Subject> subjects = new ArrayList<>();
        staffRepository.findWithUserByPartnerId(rootId).stream()
                .map(PayrollServiceImpl::toSubject)
                .forEach(subjects::add);
        teacherRepository.findByRootTenantId(rootId).stream()
                .map(PayrollServiceImpl::toSubject)
                .forEach(subjects::add);
        return subjects;
    }

    // ─────────────────────────── Hợp đồng lương ───────────────────────────

    @Override
    @Transactional
    public CompensationView setCompensation(User caller, SetCompensationRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollSubjectType type = subjectTypeOrStaff(request.subjectType());
        Subject subject = requireSubject(type, request.staffId(), ctx.rootId());

        LocalDate from = parseDateOrToday(request.effectiveFrom());
        // Đóng hợp đồng đang mở (nếu có) tại đúng ngày hợp đồng mới bắt đầu —
        // KHÔNG update baseAmount của dòng cũ, chỉ set effectiveTo.
        compensationRepository.findBySubjectTypeAndStaffIdAndEffectiveToIsNull(type, subject.id())
                .ifPresent(open -> {
                    if (from.isBefore(open.getEffectiveFrom())) {
                        throw new BusinessException("The new effective date (" + from
                                + ") cannot be earlier than the current contract (" + open.getEffectiveFrom() + ").");
                    }
                    open.setEffectiveTo(from);
                    // WHY saveAndFlush: id của bảng là IDENTITY nên dòng mới bên dưới INSERT
                    // NGAY khi persist, còn UPDATE này Hibernate hoãn tới lúc commit. Không
                    // flush → hai dòng cùng effective_to IS NULL → vỡ ux_staff_comp_open →
                    // ký lại lương cho người đã có hợp đồng luôn thất bại.
                    compensationRepository.saveAndFlush(open);
                });

        PayrollPayType payType = request.payType() == null ? PayrollPayType.MONTHLY : request.payType();
        if (payType == PayrollPayType.PER_SESSION && type != PayrollSubjectType.TEACHER) {
            throw new BusinessException("Per-session pay only applies to teachers (who have teaching schedules to count sessions).");
        }
        String currency = CurrencyResolver.fromCountry(resolvePartnerCountry(ctx.rootId()));
        StaffCompensation created = compensationRepository.save(StaffCompensation.builder()
                .partnerId(ctx.rootId())
                .staffId(subject.id())
                .subjectType(type)
                .effectiveFrom(from)
                .baseAmount(request.baseAmount())
                .payType(payType)
                .currency(currency)
                .note(request.note())
                .createdBy(caller.getId())
                .build());
        audit(ctx.rootId(), null, null, "CONTRACT_SIGNED", caller,
                subject.type() + "#" + subject.id() + " " + subject.name() + ": " + payType + " "
                        + request.baseAmount() + " " + currency + " từ " + from);

        List<CompensationAllowance> lines = new ArrayList<>();
        for (AllowanceLine line : request.allowances() == null ? List.<AllowanceLine>of() : request.allowances()) {
            if (line.itemType() != PayrollItemType.ALLOWANCE && line.itemType() != PayrollItemType.DEDUCTION) {
                throw new BusinessException("Fixed lines only accept ALLOWANCE or DEDUCTION.");
            }
            lines.add(allowanceRepository.save(CompensationAllowance.builder()
                    .compensationId(created.getId())
                    .itemType(line.itemType())
                    .label(line.label().trim())
                    .amount(line.amount())
                    .build()));
        }

        return toCompensationView(created, subject.name(), lines);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> compensationHistory(User caller, Integer staffId, PayrollSubjectType subjectType) {
        CallerContext ctx = requireManager(caller);
        PayrollSubjectType type = subjectTypeOrStaff(subjectType);
        Subject subject = requireSubject(type, staffId, ctx.rootId());
        List<StaffCompensation> comps =
                compensationRepository.findBySubjectTypeAndStaffIdOrderByEffectiveFromDesc(type, staffId);
        Map<Integer, List<CompensationAllowance>> allowances = allowancesByCompensation(comps);
        return comps.stream()
                .map(c -> toCompensationView(c, subject.name(), allowances.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> currentCompensations(User caller) {
        CallerContext ctx = requireManager(caller);
        // Tên tra theo (subjectType, id): staff #5 và teacher #5 là hai người khác nhau.
        Map<SubjectKey, String> nameByKey = new LinkedHashMap<>();
        for (Subject subject : allSubjects(ctx.rootId())) {
            nameByKey.put(new SubjectKey(subject.type(), subject.id()), subject.name());
        }
        List<StaffCompensation> open = compensationRepository.findByPartnerIdOrderByEffectiveFromDesc(ctx.rootId()).stream()
                .filter(c -> c.getEffectiveTo() == null)
                .toList();
        Map<Integer, List<CompensationAllowance>> allowances = allowancesByCompensation(open);
        return open.stream()
                .map(c -> toCompensationView(c,
                        nameByKey.get(new SubjectKey(c.getSubjectType(), c.getStaffId())),
                        allowances.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    // ─────────────────────────── Kỳ lương ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PeriodSummary> listPeriods(User caller) {
        CallerContext ctx = requireManager(caller);
        return periodRepository.findByPartnerIdOrderByPeriodDesc(ctx.rootId()).stream()
                .map(this::toPeriodSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal renewalCommissionPercent(User caller) {
        CallerContext ctx = requireManager(caller);
        return partnerRepository.findById(ctx.rootId())
                .map(Partner::getRenewalCommissionPercent)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public BigDecimal setRenewalCommissionPercent(User caller, BigDecimal percent) {
        CallerContext ctx = requireManagerWithPlan(caller);
        if (percent == null || percent.signum() < 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Commission rate must be between 0 and 100.");
        }
        Partner root = partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.rootId()));
        // Chi doi chinh sach cho cac ky sinh SAU DAY: dong da ghi giu nguyen
        // rule_percent snapshot cua no, nen ky cu khong bi tinh lai.
        root.setRenewalCommissionPercent(percent);
        partnerRepository.save(root);
        return percent;
    }

    @Override
    @Transactional
    public PeriodDetail generatePeriod(User caller, GeneratePeriodRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        LocalDate period = parsePeriod(request.period());

        PayrollPeriod payrollPeriod = periodRepository.findByPartnerIdAndPeriod(ctx.rootId(), period)
                .orElseGet(() -> periodRepository.save(PayrollPeriod.builder()
                        .partnerId(ctx.rootId())
                        .period(period)
                        .currency(CurrencyResolver.fromCountry(resolvePartnerCountry(ctx.rootId())))
                        .status(PayrollPeriodStatus.DRAFT)
                        .build()));

        if (payrollPeriod.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is locked; BASE lines cannot be regenerated.");
        }

        // asOf = ngày cuối tháng của kỳ — hợp đồng hiệu lực tại mốc đó mới được tính.
        LocalDate asOf = YearMonth.from(period).atEndOfMonth();
        List<String> warnings = new ArrayList<>();
        // Dòng phụ cấp cố định đã có trong kỳ, theo allowance_id — để đồng bộ/xoá khi hợp đồng đổi.
        Map<Integer, PayrollItem> recurringByAllowance = new HashMap<>();
        for (PayrollItem i : itemRepository.findByPeriodIdAndAllowanceIdIsNotNull(payrollPeriod.getId())) {
            recurringByAllowance.put(i.getAllowanceId(), i);
        }
        Map<RuleKey, PayrollItem> ruleItems = new HashMap<>();
        for (PayrollItem i : itemRepository.findByPeriodIdAndRuleIdIsNotNull(payrollPeriod.getId())) {
            ruleItems.put(new RuleKey(i.getRuleId(), i.getSubjectType(), i.getStaffId()), i);
        }
        boolean isNew = payrollPeriod.getStaffCount() == 0 && payrollPeriod.getLockedAt() == null;
        for (Subject subject : activeSubjects(ctx.rootId())) {
            Optional<PayrollItem> existingBase = itemRepository
                    .findByPeriodIdAndSubjectTypeAndStaffIdAndItemType(
                            payrollPeriod.getId(), subject.type(), subject.id(), PayrollItemType.BASE);
            Optional<StaffCompensation> effective =
                    compensationRepository.findEffectiveAt(subject.type(), subject.id(), asOf);

            // Hợp đồng ký bằng tiền tệ khác kỳ (partner đổi country giữa chừng): KHÔNG cộng
            // lẫn, KHÔNG tự quy đổi tỷ giá — bỏ qua + cảnh báo để người dùng ký lại.
            if (effective.isPresent() && !payrollPeriod.getCurrency().equals(effective.get().getCurrency())) {
                warnings.add(subject.name() + ": contract " + effective.get().getCurrency()
                        + " ≠ payroll period " + payrollPeriod.getCurrency() + " — skipped, the contract must be re-signed.");
                effective = Optional.empty();
            }

            // Phụ cấp/khấu trừ cố định của hợp đồng hiệu lực → 1 dòng/kỳ, bám hợp đồng khi DRAFT.
            Set<Integer> wantedAllowanceIds = new java.util.HashSet<>();
            if (effective.isPresent()) {
                for (CompensationAllowance a : allowanceRepository.findByCompensationIdOrderByIdAsc(effective.get().getId())) {
                    wantedAllowanceIds.add(a.getId());
                    PayrollItem existing = recurringByAllowance.remove(a.getId());
                    if (existing == null) {
                        itemRepository.save(PayrollItem.builder()
                                .periodId(payrollPeriod.getId())
                                .partnerId(subject.branchId())
                                .staffId(subject.id())
                                .subjectType(subject.type())
                                .itemType(a.getItemType())
                                .label(a.getLabel())
                                .amount(a.getAmount())
                                .currency(payrollPeriod.getCurrency())
                                .allowanceId(a.getId())
                                .sourceType("COMPENSATION")
                                .createdBy(caller.getId())
                                .build());
                    } else if (existing.getAmount().compareTo(a.getAmount()) != 0
                            || !Objects.equals(existing.getLabel(), a.getLabel())) {
                        existing.setAmount(a.getAmount());
                        existing.setLabel(a.getLabel());
                        itemRepository.save(existing);
                    }
                }
            }

            // Kỳ còn DRAFT thì BASE phải BÁM hợp đồng hiện hành: ký lại lương sau khi đã
            // tạo kỳ rồi bấm "tạo kỳ" lần nữa = đồng bộ. Trước đây có BASE là bỏ qua →
            // kỳ DRAFT đóng băng mức cũ, người dùng không có cách nào sửa.
            // BASE của kỳ: lương tháng, hoặc số buổi dạy × đơn giá (giáo viên PER_SESSION).
            BigDecimal baseAmount = null;
            String baseNote = null;
            PayrollPayType basePayType = null;
            BigDecimal workUnits = null;
            if (effective.isPresent()) {
                StaffCompensation comp = effective.get();
                basePayType = comp.getPayType() == null ? PayrollPayType.MONTHLY : comp.getPayType();
                if (comp.getPayType() == PayrollPayType.PER_SESSION) {
                    long sessions = classScheduleRepository.countTaughtSessions(subject.id(), period, asOf);
                    workUnits = BigDecimal.valueOf(sessions);
                    baseAmount = comp.getBaseAmount().multiply(BigDecimal.valueOf(sessions));
                    baseNote = sessions + " x " + MONEY.format(comp.getBaseAmount());
                } else if (isPartTime(basePayType)) {
                    workUnits = existingBase.map(PayrollItem::getWorkUnits).orElse(BigDecimal.ZERO);
                    baseAmount = comp.getBaseAmount().multiply(workUnits).setScale(2, RoundingMode.HALF_UP);
                    baseNote = workUnits.stripTrailingZeros().toPlainString() + " x " + MONEY.format(comp.getBaseAmount());
                } else {
                    baseAmount = comp.getBaseAmount();
                }
            }

            if (existingBase.isPresent()) {
                PayrollItem base = existingBase.get();
                if (baseAmount == null) {
                    itemRepository.delete(base);
                } else if (base.getAmount().compareTo(baseAmount) != 0
                        || !base.getCurrency().equals(effective.get().getCurrency())
                        || !Objects.equals(base.getNote(), baseNote)
                        || base.getPayType() != basePayType
                        || !Objects.equals(base.getWorkUnits(), workUnits)) {
                    base.setAmount(baseAmount);
                    base.setBaseAmount(effective.get().getBaseAmount());
                    base.setPayType(basePayType);
                    base.setWorkUnits(workUnits);
                    base.setCurrency(effective.get().getCurrency());
                    base.setNote(baseNote);
                    itemRepository.save(base);
                }
            } else if (baseAmount != null) {
                itemRepository.save(PayrollItem.builder()
                        .periodId(payrollPeriod.getId())
                        .partnerId(subject.branchId())
                        .staffId(subject.id())
                        .subjectType(subject.type())
                        .itemType(PayrollItemType.BASE)
                        // Không gán label cố định: BASE luôn hiển thị qua PayrollI18n theo
                        // lang người xem (PDF), gán tay ở đây sẽ đóng băng thành 1 ngôn ngữ.
                        .amount(baseAmount)
                        .currency(effective.get().getCurrency())
                        .baseAmount(effective.get().getBaseAmount())
                        .payType(basePayType)
                        .workUnits(workUnits)
                        .note(baseNote)
                        .createdBy(caller.getId())
                        .build());
            }

            // Khấu trừ theo quy tắc % lương cứng của tenant — 1 dòng/quy tắc/người/kỳ.
            for (PayrollDeductionRule rule : ruleRepository.findByPartnerIdAndIsActiveTrueOrderByIdAsc(ctx.rootId())) {
                if (!ruleApplies(rule, subject.type())) continue;
                PayrollItem existingRule = ruleItems.remove(new RuleKey(rule.getId(), subject.type(), subject.id()));
                if (baseAmount == null || baseAmount.signum() <= 0) {
                    if (existingRule != null) itemRepository.delete(existingRule);
                    continue;
                }
                BigDecimal amount = baseAmount.multiply(rule.getPercent())
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                if (rule.getCapAmount() != null && amount.compareTo(rule.getCapAmount()) > 0) amount = rule.getCapAmount();
                if (existingRule == null) {
                    itemRepository.save(PayrollItem.builder()
                            .periodId(payrollPeriod.getId())
                            .partnerId(subject.branchId())
                            .staffId(subject.id())
                            .subjectType(subject.type())
                            .itemType(PayrollItemType.DEDUCTION)
                            .label(rule.getLabel())
                            .amount(amount)
                            .currency(payrollPeriod.getCurrency())
                            .ruleId(rule.getId())
                            .rulePercent(rule.getPercent())
                            .baseAmount(baseAmount)
                            .sourceType("DEDUCTION_RULE")
                            .createdBy(caller.getId())
                            .build());
                } else if (existingRule.getAmount().compareTo(amount) != 0
                        || !Objects.equals(existingRule.getLabel(), rule.getLabel())) {
                    existingRule.setAmount(amount);
                    existingRule.setLabel(rule.getLabel());
                    existingRule.setRulePercent(rule.getPercent());
                    existingRule.setBaseAmount(baseAmount);
                    itemRepository.save(existingRule);
                }
            }
        }
        // Dòng theo quy tắc còn lại = quy tắc đã tắt/xoá hoặc người đã nghỉ.
        ruleItems.values().forEach(itemRepository::delete);

        // Dòng cố định còn lại = hợp đồng cũ đã đóng / người đã nghỉ → không còn căn cứ.
        recurringByAllowance.values().forEach(itemRepository::delete);

        // Hoa hồng tái tục tính Ở ĐÂY chứ không phải lúc phụ huynh trả tiền — xem
        // RenewalCommissionService để biết vì sao. Chạy TRƯỚC recomputeTotals để
        // tổng của kỳ bao gồm luôn các dòng vừa sinh.
        renewalCommissionService.accrueFor(payrollPeriod);

        recomputeTotals(payrollPeriod);
        audit(ctx.rootId(), payrollPeriod.getId(), null, isNew ? "PERIOD_CREATED" : "PERIOD_RESYNCED", caller,
                periodLabel(payrollPeriod) + " — " + payrollPeriod.getStaffCount() + " người, net " + MONEY.format(payrollPeriod.getTotalNet()));
        return buildPeriodDetail(payrollPeriod, warnings);
    }

    private record RuleKey(Integer ruleId, PayrollSubjectType type, Integer staffId) {}

    private static boolean ruleApplies(PayrollDeductionRule rule, PayrollSubjectType type) {
        String scope = rule.getAppliesTo() == null ? "ALL" : rule.getAppliesTo();
        return "ALL".equals(scope) || scope.equals(type.name());
    }

    // ─────────────────────────── Chi trả từng người ───────────────────────────

    @Override
    @Transactional
    public PeriodDetail recordPayout(User caller, Integer periodId, PayoutRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.APPROVED) {
            throw new BusinessException("Payouts can only be recorded once the period is approved (APPROVED).");
        }
        PayrollSubjectType type = subjectTypeOrStaff(request.subjectType());
        Subject subject = requireSubject(type, request.staffId(), period.getPartnerId());
        // Ghi chi trả cho đúng 1 người — chặn ngay ở người đó, không cần xét cả kỳ
        // (mirror assertPeriodHasNoSelfPayslip nhưng phạm vi hẹp hơn: markPaid/
        // approvePeriod là hành động CẢ KỲ, còn đây chỉ 1 dòng).
        assertNotEditingSelfPayslip(ctx, type, subject.id());
        if (payoutRepository.findByPeriodIdAndSubjectTypeAndStaffId(period.getId(), type, subject.id()).isPresent()) {
            throw new BusinessException("A payout has already been recorded for this person in this period.");
        }
        BigDecimal net = buildPayslip(period, subject).net();
        payoutRepository.save(PayrollPayout.builder()
                .periodId(period.getId()).partnerId(period.getPartnerId())
                .subjectType(type).staffId(subject.id())
                .amount(net).currency(period.getCurrency())
                .note(request.note()).paidAt(LocalDateTime.now()).paidBy(caller.getId())
                .build());
        audit(period.getPartnerId(), period.getId(), null, "PAYOUT", caller,
                subject.name() + ": " + MONEY.format(net) + " " + period.getCurrency());
        notifyOnePayslipReady(period, type, subject.id(), resolveLang(period.getPartnerId()));
        return buildPeriodDetail(period);
    }

    // ─────────────────────────── Quy tắc khấu trừ ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<DeductionRuleView> listDeductionRules(User caller) {
        CallerContext ctx = requireManager(caller);
        return ruleRepository.findByPartnerIdOrderByIdAsc(ctx.rootId()).stream().map(PayrollServiceImpl::toRuleView).toList();
    }

    @Override
    @Transactional
    public DeductionRuleView createDeductionRule(User caller, DeductionRuleRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        validateRule(request);
        PayrollDeductionRule saved = ruleRepository.save(PayrollDeductionRule.builder()
                .partnerId(ctx.rootId()).label(request.label().trim()).percent(request.percent())
                .capAmount(request.capAmount()).appliesTo(normalizeScope(request.appliesTo()))
                .isActive(request.active() == null || request.active()).createdBy(caller.getId()).build());
        audit(ctx.rootId(), null, null, "RULE_CREATED", caller, saved.getLabel() + " " + saved.getPercent() + "%");
        return toRuleView(saved);
    }

    @Override
    @Transactional
    public DeductionRuleView updateDeductionRule(User caller, Integer ruleId, DeductionRuleRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        validateRule(request);
        PayrollDeductionRule rule = ruleRepository.findByIdAndPartnerId(ruleId, ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Deduction rule not found: " + ruleId));
        rule.setLabel(request.label().trim());
        rule.setPercent(request.percent());
        rule.setCapAmount(request.capAmount());
        rule.setAppliesTo(normalizeScope(request.appliesTo()));
        if (request.active() != null) rule.setIsActive(request.active());
        ruleRepository.save(rule);
        audit(ctx.rootId(), null, null, "RULE_UPDATED", caller, rule.getLabel() + " " + rule.getPercent() + "% active=" + rule.getIsActive());
        return toRuleView(rule);
    }

    @Override
    @Transactional
    public void deleteDeductionRule(User caller, Integer ruleId) {
        CallerContext ctx = requireManager(caller);
        PayrollDeductionRule rule = ruleRepository.findByIdAndPartnerId(ruleId, ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Deduction rule not found: " + ruleId));
        // Dòng đã sinh ở kỳ DRAFT sẽ bị gỡ ở lần đồng bộ kế; kỳ đã khoá giữ nguyên (sổ cái).
        ruleRepository.delete(rule);
        audit(ctx.rootId(), null, null, "RULE_DELETED", caller, rule.getLabel());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeductionRuleSuggestion> suggestDeductionRules(User caller) {
        CallerContext ctx = requireManager(caller);
        String country = resolvePartnerCountry(ctx.rootId());
        String c = country == null ? "" : country.trim().toUpperCase(Locale.ROOT);
        // Mức phổ biến phần NGƯỜI LAO ĐỘNG đóng — chỉ là gợi ý, tenant chịu trách nhiệm số cuối.
        return switch (c) {
            case "VN" -> List.of(
                    new DeductionRuleSuggestion("BHXH (8%)", new BigDecimal("8.00"), "ALL"),
                    new DeductionRuleSuggestion("BHYT (1.5%)", new BigDecimal("1.50"), "ALL"),
                    new DeductionRuleSuggestion("BHTN (1%)", new BigDecimal("1.00"), "ALL"));
            case "SG" -> List.of(new DeductionRuleSuggestion("CPF employee (20%)", new BigDecimal("20.00"), "ALL"));
            case "MY" -> List.of(
                    new DeductionRuleSuggestion("EPF employee (11%)", new BigDecimal("11.00"), "ALL"),
                    new DeductionRuleSuggestion("SOCSO employee (0.5%)", new BigDecimal("0.50"), "ALL"),
                    new DeductionRuleSuggestion("EIS employee (0.2%)", new BigDecimal("0.20"), "ALL"));
            case "TH" -> List.of(new DeductionRuleSuggestion("Social Security (5%)", new BigDecimal("5.00"), "ALL"));
            case "ID" -> List.of(
                    new DeductionRuleSuggestion("BPJS Kesehatan (1%)", new BigDecimal("1.00"), "ALL"),
                    new DeductionRuleSuggestion("BPJS JHT (2%)", new BigDecimal("2.00"), "ALL"),
                    new DeductionRuleSuggestion("BPJS JP (1%)", new BigDecimal("1.00"), "ALL"));
            default -> List.of();
        };
    }

    private static void validateRule(DeductionRuleRequest r) {
        if (r.percent() == null || r.percent().signum() < 0 || r.percent().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Deduction percentage must be between 0 and 100.");
        }
        if (r.capAmount() != null && r.capAmount().signum() < 0) throw new BusinessException("Deduction cap cannot be negative.");
    }

    private static String normalizeScope(String s) {
        if (s == null || s.isBlank()) return "ALL";
        String u = s.trim().toUpperCase(Locale.ROOT);
        if (!u.equals("ALL") && !u.equals("STAFF") && !u.equals("TEACHER")) throw new BusinessException("appliesTo must be ALL/STAFF/TEACHER.");
        return u;
    }

    private static DeductionRuleView toRuleView(PayrollDeductionRule r) {
        return new DeductionRuleView(r.getId(), r.getLabel(), r.getPercent(), r.getCapAmount(), r.getAppliesTo(), Boolean.TRUE.equals(r.getIsActive()));
    }

    // ─────────────────────────── Audit ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AuditView> periodAudit(User caller, Integer periodId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        return auditRepository.findTop200ByPeriodIdOrderByIdDesc(period.getId()).stream()
                .map(a -> new AuditView(a.getId(), a.getAction(), a.getDetail(), a.getItemId(), userName(a.getUserId()), a.getCreatedAt()))
                .toList();
    }

    /** Append-only. Không bao giờ ném — audit lỗi không được chặn nghiệp vụ. */
    private void audit(Integer partnerId, Integer periodId, Integer itemId, String action, User user, String detail) {
        try {
            auditRepository.save(PayrollAudit.builder()
                    .partnerId(partnerId).periodId(periodId).itemId(itemId)
                    .action(action).detail(detail == null ? null : detail.substring(0, Math.min(detail.length(), 2000)))
                    .userId(user == null ? null : user.getId()).build());
        } catch (RuntimeException ignored) {
            // audit không được kéo nghiệp vụ đổ
        }
    }

    @Override
    @Transactional
    public ItemView updateItem(User caller, Integer periodId, Integer itemId, UpdateItemRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is locked — recorded lines cannot be edited; add an offsetting ADJUSTMENT instead.");
        }
        PayrollItem item = itemRepository.findById(itemId)
                .filter(i -> i.getPeriodId().equals(period.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + itemId));
        if (item.getItemType() == PayrollItemType.BASE || item.getAllowanceId() != null || item.getRuleId() != null || item.getSourceRefId() != null) {
            throw new BusinessException("Auto-generated line — edit the salary contract instead of the line.");
        }
        assertNotEditingSelfPayslip(ctx, item.getSubjectType(), item.getStaffId());
        if (request.amount() != null) {
            if (request.amount().signum() == 0) throw new BusinessException("Amount must not be 0.");
            item.setAmount(request.amount());
        }
        if (request.label() != null) item.setLabel(request.label().isBlank() ? null : request.label().trim());
        if (request.note() != null) item.setNote(request.note().isBlank() ? null : request.note().trim());
        BigDecimal before = item.getAmount();
        itemRepository.save(item);
        recomputeTotals(period);
        Subject subject = requireSubject(item.getSubjectType(), item.getStaffId(), period.getPartnerId());
        audit(period.getPartnerId(), period.getId(), item.getId(), "ITEM_UPDATED", caller,
                subject.name() + ": " + item.getItemType() + " " + MONEY.format(before) + " → " + MONEY.format(item.getAmount()));
        return toItemView(item, subject.name());
    }

    @Override
    @Transactional
    public PeriodDetail setWorkUnits(User caller, Integer periodId, SetWorkUnitsRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("Work units can only be changed while the payroll period is DRAFT.");
        }
        PayrollSubjectType type = subjectTypeOrStaff(request.subjectType());
        assertNotEditingSelfPayslip(ctx, type, request.staffId());
        PayrollItem base = itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdAndItemType(
                        periodId, type, request.staffId(), PayrollItemType.BASE)
                .orElseThrow(() -> new ResourceNotFoundException("BASE payroll item not found."));
        if (!isPartTime(base.getPayType()) || base.getBaseAmount() == null) {
            throw new BusinessException("Work units only apply to hourly, daily or weekly contracts.");
        }
        BigDecimal units = request.workUnits().setScale(2, RoundingMode.HALF_UP);
        base.setWorkUnits(units);
        base.setAmount(base.getBaseAmount().multiply(units).setScale(2, RoundingMode.HALF_UP));
        base.setNote(units.stripTrailingZeros().toPlainString() + " x " + MONEY.format(base.getBaseAmount()));
        itemRepository.save(base);

        for (PayrollItem deduction : itemRepository.findByPeriodIdAndRuleIdIsNotNull(periodId)) {
            if (deduction.getSubjectType() != type || !deduction.getStaffId().equals(request.staffId())) continue;
            PayrollDeductionRule rule = ruleRepository.findById(deduction.getRuleId()).orElse(null);
            BigDecimal amount = base.getAmount().multiply(deduction.getRulePercent())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (rule != null && rule.getCapAmount() != null && amount.compareTo(rule.getCapAmount()) > 0) {
                amount = rule.getCapAmount();
            }
            deduction.setAmount(amount);
            deduction.setBaseAmount(base.getAmount());
            itemRepository.save(deduction);
        }
        recomputeTotals(period);
        Subject subject = requireSubject(type, request.staffId(), period.getPartnerId());
        audit(period.getPartnerId(), periodId, base.getId(), "WORK_UNITS_UPDATED", caller,
                subject.name() + ": " + base.getPayType() + " " + units + " x " + base.getBaseAmount());
        return buildPeriodDetail(period);
    }

    private static boolean isPartTime(PayrollPayType type) {
        return type == PayrollPayType.HOURLY || type == PayrollPayType.DAILY || type == PayrollPayType.WEEKLY;
    }

    // ─────────────────────────── Import / Export Excel ───────────────────────────

    /** Cột theo thứ tự cố định: Tên | Loại | Số tiền | Nhãn | Ghi chú. Header bỏ qua. */
    private static final int COL_NAME = 0, COL_TYPE = 1, COL_AMOUNT = 2, COL_LABEL = 3, COL_NOTE = 4;

    @Override
    @Transactional
    public BulkImportResult importItems(User caller, Integer periodId, MultipartFile file, boolean commit) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is locked — bulk import is only allowed while it is a draft.");
        }
        ExcelImportSupport.validateXlsx(file, "File is empty.", "Only .xlsx files are accepted.");

        // Khớp tên: chuẩn hoá (bỏ dấu, thường hoá) để "Nguyễn Văn A" khớp "nguyen van a".
        // Trùng tên giữa nhân sự và giáo viên → dòng lỗi, bắt người dùng ghi rõ "(GV)".
        Map<String, List<Subject>> byName = new HashMap<>();
        for (Subject s : activeSubjects(period.getPartnerId())) {
            byName.computeIfAbsent(ExcelImportSupport.normalize(s.name()), k -> new ArrayList<>()).add(s);
        }

        List<BulkImportResult.RowResult> rows = new ArrayList<>();
        List<PayrollItem> toSave = new ArrayList<>();
        int errors = 0;
        try (Workbook wb = ExcelImportSupport.openWorkbook(file, "The file is not a valid xlsx file.", "Could not read the file.")) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            List<Integer> cols = List.of(COL_NAME, COL_TYPE, COL_AMOUNT, COL_LABEL, COL_NOTE);
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || ExcelImportSupport.isBlankRow(row, cols, fmt)) continue;
                String name = ExcelImportSupport.cell(row, COL_NAME, fmt);
                String typeRaw = ExcelImportSupport.cell(row, COL_TYPE, fmt);
                String amountRaw = ExcelImportSupport.cell(row, COL_AMOUNT, fmt);
                String label = ExcelImportSupport.cell(row, COL_LABEL, fmt);
                String note = ExcelImportSupport.cell(row, COL_NOTE, fmt);
                int rowNo = r + 1;

                PayrollItemType type = parseItemType(typeRaw);
                if (type == null || type == PayrollItemType.BASE) {
                    rows.add(new BulkImportResult.RowResult("Sheet1", rowNo, "ITEM", name, typeRaw,
                            BulkImportResult.RowStatus.ERROR, "Invalid type (ALLOWANCE/COMMISSION/BONUS/DEDUCTION/ADJUSTMENT)."));
                    errors++;
                    continue;
                }
                BigDecimal amount;
                try {
                    amount = new BigDecimal(amountRaw.replace(",", "").replace(" ", "").trim());
                } catch (NumberFormatException e) {
                    amount = null;
                }
                if (amount == null || amount.signum() == 0) {
                    rows.add(new BulkImportResult.RowResult("Sheet1", rowNo, "ITEM", name, typeRaw,
                            BulkImportResult.RowStatus.ERROR, "Invalid amount: " + amountRaw));
                    errors++;
                    continue;
                }
                List<Subject> matches = byName.getOrDefault(ExcelImportSupport.normalize(name), List.of());
                if (matches.size() != 1) {
                    rows.add(new BulkImportResult.RowResult("Sheet1", rowNo, "ITEM", name, typeRaw,
                            BulkImportResult.RowStatus.ERROR,
                            matches.isEmpty() ? "No active staff member/teacher with this name was found."
                                              : "Several people share this name — enter this line manually."));
                    errors++;
                    continue;
                }
                Subject subject = matches.get(0);
                if (!ctx.isOwner() && isSelf(ctx, subject.type(), subject.id())) {
                    rows.add(new BulkImportResult.RowResult("Sheet1", rowNo, "ITEM", name, typeRaw,
                            BulkImportResult.RowStatus.ERROR,
                            "You cannot add payroll lines for yourself — ask the school owner to do it."));
                    errors++;
                    continue;
                }
                toSave.add(PayrollItem.builder()
                        .periodId(period.getId())
                        .partnerId(period.getPartnerId())
                        .staffId(subject.id())
                        .subjectType(subject.type())
                        .itemType(type)
                        .label(label.isBlank() ? null : label.trim())
                        .amount(type == PayrollItemType.DEDUCTION ? amount.abs() : amount)
                        .currency(period.getCurrency())
                        .note(note.isBlank() ? null : note.trim())
                        .createdBy(caller.getId())
                        .build());
                rows.add(new BulkImportResult.RowResult("Sheet1", rowNo, "ITEM", subject.name(), type.name(),
                        BulkImportResult.RowStatus.CREATE, null));
            }
        } catch (IOException e) {
            throw new BusinessException("Could not read the file: " + e.getMessage());
        }

        if (commit && !toSave.isEmpty()) {
            itemRepository.saveAll(toSave);
            recomputeTotals(period);
            audit(period.getPartnerId(), period.getId(), null, "ITEMS_IMPORTED", caller, toSave.size() + " dòng từ Excel");
        }
        return new BulkImportResult(commit, false, null, rows.size(), toSave.size(), 0, 0, errors,
                List.of(new BulkImportResult.KindCount("ITEM", toSave.size())), rows);
    }

    /** Nhận cả mã enum lẫn nhãn tiếng Việt/Anh phổ biến. */
    private static PayrollItemType parseItemType(String raw) {
        if (raw == null) return null;
        String s = ExcelImportSupport.normalize(raw);
        return switch (s) {
            case "allowance", "phu cap", "phụ cấp" -> PayrollItemType.ALLOWANCE;
            case "commission", "hoa hong" -> PayrollItemType.COMMISSION;
            case "bonus", "thuong" -> PayrollItemType.BONUS;
            case "deduction", "khau tru", "tru" -> PayrollItemType.DEDUCTION;
            case "adjustment", "dieu chinh" -> PayrollItemType.ADJUSTMENT;
            default -> {
                try { yield PayrollItemType.valueOf(raw.trim().toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException e) { yield null; }
            }
        };
    }

    @Override
    public byte[] importTemplateXlsx() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Items");
            String[] headers = {"Name / Tên", "Type (ALLOWANCE|COMMISSION|BONUS|DEDUCTION|ADJUSTMENT)",
                    "Amount / Số tiền", "Label / Nhãn", "Note / Ghi chú"};
            Row h = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) h.createCell(i).setCellValue(headers[i]);
            Row ex = sheet.createRow(1);
            ex.createCell(0).setCellValue("Nguyen Van A");
            ex.createCell(1).setCellValue("ALLOWANCE");
            ex.createCell(2).setCellValue(500000);
            ex.createCell(3).setCellValue("Phụ cấp xăng xe");
            ex.createCell(4).setCellValue("");
            for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("Could not create the template file: " + e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportPeriodXlsx(User caller, Integer periodId) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        PeriodDetail detail = buildPeriodDetail(period);
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Payroll " + YearMonth.from(period.getPeriod()));
            String[] headers = {"Name", "Type", "Position", "Base", "Allowance", "Commission", "Bonus",
                    "Deduction", "Adjustment", "Net", "Currency"};
            Row h = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) h.createCell(i).setCellValue(headers[i]);
            int r = 1;
            for (StaffRow row : detail.rows()) {
                Row x = sheet.createRow(r++);
                x.createCell(0).setCellValue(row.staffName() == null ? "" : row.staffName());
                x.createCell(1).setCellValue(row.subjectType().name());
                x.createCell(2).setCellValue(row.position() == null ? "" : row.position());
                x.createCell(3).setCellValue(row.base().doubleValue());
                x.createCell(4).setCellValue(row.allowance().doubleValue());
                x.createCell(5).setCellValue(row.commission().doubleValue());
                x.createCell(6).setCellValue(row.bonus().doubleValue());
                x.createCell(7).setCellValue(row.deduction().doubleValue());
                x.createCell(8).setCellValue(row.adjustment().doubleValue());
                x.createCell(9).setCellValue(row.net().doubleValue());
                x.createCell(10).setCellValue(period.getCurrency());
            }
            Row total = sheet.createRow(r + 1);
            total.createCell(0).setCellValue("TOTAL");
            total.createCell(9).setCellValue(period.getTotalNet().doubleValue());
            total.createCell(10).setCellValue(period.getCurrency());
            for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("Could not create the Excel file: " + e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PayrollOverview overview(User caller) {
        CallerContext ctx = requireManager(caller);
        LocalDate thisMonth = YearMonth.now().atDay(1);
        PeriodSummary current = periodRepository.findByPartnerIdAndPeriod(ctx.rootId(), thisMonth)
                .map(this::toPeriodSummary).orElse(null);
        int pending = proposalRepository.findByRootPartnerIdAndStatusOrderByCreatedAtAsc(ctx.rootId(), "PENDING").size();
        List<StaffCompensation> open = compensationRepository.findByPartnerIdOrderByEffectiveFromDesc(ctx.rootId()).stream()
                .filter(c -> c.getEffectiveTo() == null).toList();
        Set<SubjectKey> contracted = new java.util.HashSet<>();
        open.forEach(c -> contracted.add(new SubjectKey(c.getSubjectType(), c.getStaffId())));
        int without = 0;
        for (Subject s : activeSubjects(ctx.rootId())) {
            if (!contracted.contains(new SubjectKey(s.type(), s.id()))) without++;
        }
        return new PayrollOverview(current, pending, open.size(), without);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodDetail periodDetail(User caller, Integer periodId) {
        return periodDetail(caller, periodId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodDetail periodDetail(User caller, Integer periodId, Integer branchId) {
        CallerContext ctx = requireManager(caller);
        if (branchId != null && !ctx.visiblePartnerIds().contains(branchId)) {
            throw new ForbiddenException("Payroll branch is outside your visible scope.");
        }
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        return buildPeriodDetail(period, List.of(), branchId);
    }

    @Override
    @Transactional
    public ItemView addItem(User caller, Integer periodId, AddItemRequest request) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT && request.itemType() != PayrollItemType.ADJUSTMENT) {
            throw new BusinessException("The payroll period is locked — only ADJUSTMENT lines can be added.");
        }
        if (request.itemType() == PayrollItemType.BASE) {
            throw new BusinessException("BASE lines are generated automatically when the period is created and cannot be added manually.");
        }
        assertNotEditingSelfPayslip(ctx, request.subjectType(), request.staffId());
        Subject subject = requireSubject(
                subjectTypeOrStaff(request.subjectType()), request.staffId(), period.getPartnerId());

        PayrollItem saved = itemRepository.save(PayrollItem.builder()
                .periodId(period.getId())
                .partnerId(period.getPartnerId())
                .staffId(subject.id())
                .subjectType(subject.type())
                .itemType(request.itemType())
                .label(request.label())
                .amount(request.amount())
                .currency(period.getCurrency())
                .note(request.note())
                .createdBy(caller.getId())
                .build());

        recomputeTotals(period);
        audit(period.getPartnerId(), period.getId(), saved.getId(), "ITEM_ADDED", caller,
                subject.name() + ": " + saved.getItemType() + " " + MONEY.format(saved.getAmount()) + (saved.getLabel() != null ? " (" + saved.getLabel() + ")" : ""));
        return toItemView(saved, subject.name());
    }

    @Override
    @Transactional
    public void removeItem(User caller, Integer periodId, Integer itemId) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is locked — recorded lines cannot be deleted; add an offsetting ADJUSTMENT instead.");
        }
        PayrollItem item = itemRepository.findById(itemId)
                .filter(i -> i.getPeriodId().equals(period.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Payroll item not found: " + itemId));
        if (item.getItemType() == PayrollItemType.BASE) {
            throw new BusinessException("BASE lines cannot be deleted — edit the salary contract instead.");
        }
        assertNotEditingSelfPayslip(ctx, item.getSubjectType(), item.getStaffId());
        itemRepository.delete(item);
        recomputeTotals(period);
        audit(period.getPartnerId(), period.getId(), itemId, "ITEM_REMOVED", caller,
                item.getSubjectType() + "#" + item.getStaffId() + ": " + item.getItemType() + " " + MONEY.format(item.getAmount()));
    }

    @Override
    @Transactional
    public PeriodDetail lockPeriod(User caller, Integer periodId) {
        requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is not in DRAFT status.");
        }
        boolean missingPartTimeUnits = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(periodId).stream()
                .anyMatch(i -> i.getItemType() == PayrollItemType.BASE && isPartTime(i.getPayType())
                        && (i.getWorkUnits() == null || i.getWorkUnits().signum() == 0));
        if (missingPartTimeUnits) {
            throw new BusinessException("Enter work units for every hourly, daily or weekly worker before locking the period.");
        }
        recomputeTotals(period);
        period.setStatus(PayrollPeriodStatus.LOCKED);
        period.setLockedAt(java.time.LocalDateTime.now());
        period.setLockedBy(caller.getId());
        periodRepository.save(period);
        audit(period.getPartnerId(), period.getId(), null, "LOCKED", caller, periodLabel(period));
        // Chủ trường là người duyệt chi — nhắc ngay, kẻo kỳ nằm chờ tới khi kế toán gọi điện.
        partnerRepository.findById(period.getPartnerId()).map(Partner::getUserId)
                .filter(uid -> !uid.equals(caller.getId()))
                .ifPresent(uid -> notificationService.notifyStaffUser(period.getPartnerId(), uid,
                        StaffNotice.PAYROLL_LOCKED, periodLabel(period), "/admin/payroll"));
        return buildPeriodDetail(period);
    }

    @Override
    @Transactional
    public PeriodDetail approvePeriod(User caller, Integer periodId) {
        // Chủ trường HOẶC kế toán root — user chốt 2026-09-11: kế toán được duyệt + xác nhận chi.
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.LOCKED) {
            throw new BusinessException("Only locked (LOCKED) periods can be approved.");
        }
        assertPeriodHasNoSelfPayslip(ctx, period);
        period.setStatus(PayrollPeriodStatus.APPROVED);
        period.setApprovedAt(java.time.LocalDateTime.now());
        period.setApprovedBy(caller.getId());
        periodRepository.save(period);
        audit(period.getPartnerId(), period.getId(), null, "APPROVED", caller, periodLabel(period));
        // Kế toán chuyển tiền — báo họ biết đã được phép chi.
        notificationService.notifyStaffRole(period.getPartnerId(), StaffRole.ACCOUNTANT,
                StaffNotice.PAYROLL_APPROVED, periodLabel(period), "/admin/payroll");
        return buildPeriodDetail(period);
    }

    @Override
    @Transactional
    public PeriodDetail markPaid(User caller, Integer periodId) {
        CallerContext ctx = requireManagerWithPlan(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        if (period.getStatus() != PayrollPeriodStatus.APPROVED) {
            throw new BusinessException("Only approved (APPROVED) periods can be paid out.");
        }
        assertPeriodHasNoSelfPayslip(ctx, period);
        period.setStatus(PayrollPeriodStatus.PAID);
        period.setPaidAt(java.time.LocalDateTime.now());
        period.setPaidBy(caller.getId());
        periodRepository.save(period);
        // Ghi nốt payout cho người chưa được ghi nhận riêng; chỉ họ mới nhận thông báo
        // (người đã ghi payout lẻ đã được báo lúc đó).
        Set<SubjectKey> alreadyPaid = new java.util.HashSet<>();
        payoutRepository.findByPeriodId(period.getId()).forEach(p -> alreadyPaid.add(new SubjectKey(p.getSubjectType(), p.getStaffId())));
        String lang = resolveLang(period.getPartnerId());
        Set<SubjectKey> seen = new java.util.HashSet<>();
        for (PayrollItem item : itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId())) {
            SubjectKey key = new SubjectKey(item.getSubjectType(), item.getStaffId());
            if (!seen.add(key) || alreadyPaid.contains(key)) continue;
            BigDecimal net = netOf(period, key);
            payoutRepository.save(PayrollPayout.builder()
                    .periodId(period.getId()).partnerId(period.getPartnerId())
                    .subjectType(key.type()).staffId(key.id())
                    .amount(net).currency(period.getCurrency())
                    .paidAt(LocalDateTime.now()).paidBy(caller.getId()).build());
            notifyOnePayslipReady(period, key.type(), key.id(), lang);
        }
        audit(period.getPartnerId(), period.getId(), null, "PAID", caller, periodLabel(period));
        return buildPeriodDetail(period);
    }

    private BigDecimal netOf(PayrollPeriod period, SubjectKey key) {
        BigDecimal net = BigDecimal.ZERO;
        for (PayrollItem i : itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(period.getId(), key.type(), key.id())) {
            net = i.getItemType() == PayrollItemType.DEDUCTION ? net.subtract(i.getAmount().abs()) : net.add(i.getAmount());
        }
        return net;
    }

    private String resolveLang(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .map(Partner::getSourceLang).filter(l -> l != null && !l.isBlank()).orElse("en");
    }

    private void notifyOnePayslipReady(PayrollPeriod period, PayrollSubjectType type, Integer id, String lang) {
        if (type == PayrollSubjectType.TEACHER) {
            teacherRepository.findById(id).map(Teacher::getUserId)
                    .ifPresent(uid -> notificationService.notifyTeacherUser(period.getPartnerId(), uid,
                            StaffNotice.PAYSLIP_READY.title(lang), periodLabel(period), "/payslip/" + period.getId()));
        } else {
            staffRepository.findById(id).map(Staff::getUserId)
                    .ifPresent(uid -> notificationService.notifyStaffUser(period.getPartnerId(), uid,
                            StaffNotice.PAYSLIP_READY, periodLabel(period), "/admin/my-payslip"));
        }
    }

    /** "09/2026" — subject của thông báo, không dịch. */
    private static String periodLabel(PayrollPeriod period) {
        YearMonth ym = YearMonth.from(period.getPeriod());
        return String.format("%02d/%d", ym.getMonthValue(), ym.getYear());
    }

    // ─────────────────────────── Payslip ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<MyPeriod> myPeriods(User caller) {
        // Chủ trường không có hồ sơ nhân sự → danh sách rỗng, không 403: màn "Phiếu lương
        // của tôi" nằm trong menu chung, trả lỗi là biến trang thành toast đỏ vô nghĩa.
        Optional<Subject> maybeSelf = findSelf(caller);
        if (maybeSelf.isEmpty()) return List.of();
        Subject self = maybeSelf.get();
        return itemRepository.findVisiblePeriodsForSubject(self.type(), self.id(), SELF_VISIBLE_STATUSES).stream()
                // Người từng làm ở trung tâm khác vẫn còn dòng lương cũ mang id đó; chỉ trả
                // về kỳ của cây tenant mà họ đang thuộc.
                .filter(period -> belongsToRoot(self, period.getPartnerId()))
                .map(period -> new MyPeriod(period.getId(), period.getPeriod(), period.getStatus(),
                        period.getCurrency(), buildPayslip(period, self).net()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Payslip myPayslip(User caller, Integer periodId) {
        Subject self = resolveSelf(caller);
        PayrollPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found: " + periodId));
        // WHY hai chặn này: periodId là số tăng dần toàn hệ thống nên đoán được. Thiếu
        // check tenant thì một nhân sự đọc được tên/địa chỉ/logo trung tâm khác qua chính
        // phiếu lương rỗng của mình; thiếu check trạng thái thì họ đọc được số đang sửa dở.
        if (!belongsToRoot(self, period.getPartnerId())) {
            throw new ForbiddenException("The payroll period does not belong to your center.");
        }
        if (!SELF_VISIBLE_STATUSES.contains(period.getStatus())) {
            throw new ForbiddenException("The payroll period has not been approved for payout — payslips are not available yet.");
        }
        return buildPayslip(period, self);
    }

    @Override
    @Transactional(readOnly = true)
    public Payslip staffPayslip(User caller, Integer periodId, Integer staffId, PayrollSubjectType subjectType) {
        requireManager(caller);
        PayrollPeriod period = findOwnedPeriod(caller, periodId);
        Subject subject = requireSubject(subjectTypeOrStaff(subjectType), staffId, period.getPartnerId());
        return buildPayslip(period, subject);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] payslipPdf(User caller, Integer periodId, Integer staffId, PayrollSubjectType subjectType, String lang) {
        Payslip slip = staffId != null
                ? staffPayslip(caller, periodId, staffId, subjectType)
                : myPayslip(caller, periodId);
        String html = renderPayslipHtml(slip, lang);
        return pdfRenderSupport.toPdf(html, "payslip", periodId);
    }

    // ─────────────────────────── Internal ───────────────────────────

    /** Chủ trường (root owner) hoặc ACCOUNTANT ở root — được quản lý toàn bộ vòng đời bảng lương. */
    private CallerContext requireManager(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        boolean allowed = ctx.isRootOwner() || (ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT);
        if (!allowed) {
            throw new ForbiddenException("Only the school owner or accountant can manage payroll.");
        }
        return ctx;
    }

    /**
     * Quản lý + gói phải có PAYROLL. Chỉ gọi ở thao tác GHI: tenant Trial vẫn đọc/xuất
     * được bảng đã tạo, nhưng không tạo kỳ mới / ký lương / sửa dòng cho tới khi nâng gói.
     */
    private CallerContext requireManagerWithPlan(User caller) {
        CallerContext ctx = requireManager(caller);
        quotaValidator.assertFeatureAllowed(
                com.moovpark.moovparkbackend.services.quota.PlanFeature.PAYROLL, ctx.rootId());
        return ctx;
    }

    private PayrollPeriod findOwnedPeriod(User caller, Integer periodId) {
        CallerContext ctx = callerContextService.resolve(caller);
        PayrollPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found: " + periodId));
        if (!period.getPartnerId().equals(ctx.rootId())) {
            throw new ForbiddenException("The payroll period does not belong to your tenant.");
        }
        return period;
    }

    /**
     * ROLE-AUDIT P0-8 (Đợt D, bổ sung 22/09/2026): {@code caller} là chính chủ thể
     * {@code (subjectType, staffId)} — tách vai (separation of duties) cho kế toán,
     * người duy nhất ngoài chủ trường được duyệt/chi lương (quyết định 11/09/2026).
     * Chỉ có nghĩa với STAFF: chủ trường không phải staff nên không bao giờ "tự
     * duyệt cho mình" qua đường này; TEACHER không tự thao tác bảng lương admin.
     */
    private boolean isSelf(CallerContext ctx, PayrollSubjectType subjectType, Integer staffId) {
        return subjectTypeOrStaff(subjectType) == PayrollSubjectType.STAFF
                && ctx.staffId() != null && ctx.staffId().equals(staffId);
    }

    /**
     * ROLE-AUDIT P0-8: không ai được duyệt/xác nhận chi 1 kỳ lương CÓ CHỨA phiếu
     * lương của chính mình — hành động đó chỉ chủ trường làm được khi rơi vào
     * trường hợp này. Chủ trường (owner) không phải staff nên luôn bỏ qua kiểm tra
     * này (owner không thể "tự duyệt lương cho mình" qua bảng lương staff).
     */
    private void assertPeriodHasNoSelfPayslip(CallerContext ctx, PayrollPeriod period) {
        if (ctx.isOwner() || ctx.staffId() == null) return;
        boolean containsSelf = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId()).stream()
                .anyMatch(i -> isSelf(ctx, i.getSubjectType(), i.getStaffId()));
        if (containsSelf) {
            throw new ForbiddenException(
                    "This payroll period contains your own payslip — ask the school owner to approve/pay it.");
        }
    }

    /**
     * ROLE-AUDIT P0-8: không ai tự sửa/thêm dòng lương (thưởng/phụ cấp/điều chỉnh)
     * cho chính phiếu lương của mình, bất kể kỳ đang ở trạng thái nào. Chủ trường
     * không giới hạn.
     */
    private void assertNotEditingSelfPayslip(CallerContext ctx, PayrollSubjectType subjectType, Integer staffId) {
        if (ctx.isOwner()) return;
        if (isSelf(ctx, subjectType, staffId)) {
            throw new ForbiddenException(
                    "You cannot edit/add your own payroll lines — ask the school owner to do it.");
        }
    }

    private void recomputeTotals(PayrollPeriod period) {
        List<PayrollItem> items = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId());
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deduction = BigDecimal.ZERO;
        for (PayrollItem item : items) {
            if (item.getItemType() == PayrollItemType.DEDUCTION) {
                deduction = deduction.add(item.getAmount().abs());
            } else {
                gross = gross.add(item.getAmount());
            }
        }
        period.setTotalGross(gross);
        period.setTotalDeduction(deduction);
        period.setTotalNet(gross.subtract(deduction));
        period.setStaffCount((int) items.stream().map(PayrollItem::getStaffId).distinct().count());
        periodRepository.save(period);
    }

    private PeriodDetail buildPeriodDetail(PayrollPeriod period) {
        return buildPeriodDetail(period, List.of());
    }

    private PeriodDetail buildPeriodDetail(PayrollPeriod period, List<String> warnings) {
        return buildPeriodDetail(period, warnings, null);
    }

    private PeriodDetail buildPeriodDetail(PayrollPeriod period, List<String> warnings, Integer branchId) {
        List<PayrollItem> allItems = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId());
        List<PayrollItem> items = branchId == null ? allItems
                : allItems.stream().filter(item -> branchId.equals(item.getPartnerId())).toList();
        Map<Integer, String> branchNames = partnerRepository.findAllById(
                        items.stream().map(PayrollItem::getPartnerId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        Map<SubjectKey, Subject> subjectByKey = new LinkedHashMap<>();
        for (Subject subject : allSubjects(period.getPartnerId())) {
            subjectByKey.put(new SubjectKey(subject.type(), subject.id()), subject);
        }

        Map<SubjectKey, LocalDateTime> paidAtByKey = new HashMap<>();
        payoutRepository.findByPeriodId(period.getId())
                .forEach(p -> paidAtByKey.put(new SubjectKey(p.getSubjectType(), p.getStaffId()), p.getPaidAt()));

        Map<SubjectKey, RowAccumulator> accumulators = new LinkedHashMap<>();
        for (PayrollItem item : items) {
            SubjectKey key = new SubjectKey(item.getSubjectType(), item.getStaffId());
            RowAccumulator acc = accumulators.computeIfAbsent(key, k -> {
                Subject subject = subjectByKey.get(k);
                // Nghỉ việc giữa kỳ vẫn phải hiện trên bảng — tiền đã ghi thì không được biến mất.
                return new RowAccumulator(k.id(), k.type(), item.getPartnerId(),
                        branchNames.getOrDefault(item.getPartnerId(), "#" + item.getPartnerId()),
                        subject != null ? subject.name() : "(đã xoá)",
                        subject != null ? subject.position() : null,
                        paidAtByKey.get(k));
            });
            acc.add(item);
        }

        List<StaffRow> rows = accumulators.values().stream()
                .map(RowAccumulator::build)
                .sorted(Comparator.comparing(StaffRow::staffName, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        PeriodSummary summary = branchId == null ? toPeriodSummary(period) : filteredSummary(period, rows);
        return new PeriodDetail(summary, rows, warnings);
    }

    private PeriodSummary filteredSummary(PayrollPeriod period, List<StaffRow> rows) {
        BigDecimal gross = rows.stream().map(r -> r.base().add(r.allowance()).add(r.commission())
                .add(r.bonus()).add(r.adjustment())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal deduction = rows.stream().map(StaffRow::deduction).reduce(BigDecimal.ZERO, BigDecimal::add);
        PeriodSummary source = toPeriodSummary(period);
        return new PeriodSummary(source.id(), source.period(), source.status(), source.currency(), gross, deduction,
                gross.subtract(deduction), rows.size(), source.lockedAt(), source.lockedByName(),
                source.approvedAt(), source.approvedByName(), source.paidAt(), source.paidByName());
    }

    private Payslip buildPayslip(PayrollPeriod period, Subject subject) {
        List<PayrollItem> items = itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(
                period.getId(), subject.type(), subject.id());
        List<ItemView> views = items.stream().map(i -> toItemView(i, subject.name())).toList();

        // Tách gross/deduction ngay tại nguồn: PDF lẫn UI đều cần cùng 3 con số này,
        // để mỗi bên tự cộng lại là mở đường cho hai chỗ hiển thị lệch nhau.
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deduction = BigDecimal.ZERO;
        for (PayrollItem i : items) {
            if (i.getItemType() == PayrollItemType.DEDUCTION) {
                deduction = deduction.add(i.getAmount().abs());
            } else {
                gross = gross.add(i.getAmount());
            }
        }

        Partner center = partnerRepository.findById(period.getPartnerId()).orElse(null);
        return new Payslip(
                subject.name(), subject.position(), period.getPeriod(), period.getCurrency(),
                views, gross.subtract(deduction),
                center != null ? center.getName() : null,
                center != null ? center.getAddress() : null,
                center != null ? center.getPhone() : null,
                center != null ? center.getAvatarUrl() : null,
                subject.email(), subject.phone(),
                period.getStatus(), gross, deduction);
    }

    // ─────────────────────────── Render PDF ───────────────────────────

    /** Tiền: nhóm hàng nghìn, bỏ đuôi ".00" vô nghĩa của BigDecimal scale 2. */
    private static final DecimalFormat MONEY =
            new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));

    private static final String INK = "#0b1f3a";

    /**
     * Phiếu lương → XHTML cho OpenHTMLtoPDF.
     *
     * <p>WHY {@code font-family:'DejaVu Sans'} là bắt buộc: {@link PdfRenderSupport} chỉ
     * <i>đăng ký</i> font Unicode, HTML phải tự <i>chọn</i> nó. Không khai báo → renderer
     * rơi về font mặc định chỉ có Latin-1 → mọi dấu tiếng Việt thành "#"
     * ("Phiếu lương" → "Phi#u l##ng"). Đây chính là bug đang thấy.</p>
     *
     * <p>Layout dùng {@code <table>} chứ không flexbox — renderer không hỗ trợ flexbox.
     * Nhãn cố định qua {@link PayrollI18n} (catalog tĩnh, PDF render ngoài request scope
     * của MessageSource) — {@code lang} theo locale người xem bấm xuất, null → vi.</p>
     */
    private String renderPayslipHtml(Payslip slip, String lang) {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>").append(payslipCss()).append("</style></head><body>");

        appendPayslipHeader(sb, slip, lang);
        appendPayslipInfo(sb, slip, lang);
        appendPayslipItems(sb, slip, lang);

        sb.append("<div class=\"sign\"><table class=\"sign-tbl\"><tr>")
                .append("<td>").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SIGN_PREPARER)))
                .append("<div class=\"sign-line\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SIGN_HINT))).append("</div></td>")
                .append("<td>").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SIGN_RECEIVER)))
                .append("<div class=\"sign-line\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SIGN_HINT))).append("</div></td>")
                .append("</tr></table></div>");
        sb.append("<div class=\"foot\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.FOOTER))).append("</div>");

        return sb.append("</body></html>").toString();
    }

    private void appendPayslipHeader(StringBuilder sb, Payslip slip, String lang) {
        String logo = pdfRenderSupport.resolveImageSrc(slip.centerLogoUrl());
        sb.append("<table class=\"hdr\"><tr>");
        sb.append("<td class=\"hdr-left\">");
        if (logo != null) {
            sb.append("<img class=\"logo\" src=\"").append(esc(logo)).append("\"/>");
        }
        sb.append("<div class=\"center-name\">").append(esc(nvl(slip.centerName(), "—"))).append("</div>");
        if (isFilled(slip.centerAddress())) {
            sb.append("<div class=\"center-meta\">").append(esc(slip.centerAddress())).append("</div>");
        }
        if (isFilled(slip.centerPhone())) {
            sb.append("<div class=\"center-meta\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.PHONE_PREFIX)))
                    .append(" ").append(esc(slip.centerPhone())).append("</div>");
        }
        sb.append("</td>");
        sb.append("<td class=\"hdr-right\"><div class=\"banner\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.BANNER))).append("</div>")
                .append("<div class=\"period\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.PERIOD_PREFIX)))
                .append(" ").append(formatPeriod(slip.period())).append("</div>")
                .append("<div class=\"period\">").append(esc(PayrollI18n.statusLabel(lang, slip.status()))).append("</div>")
                .append("</td>");
        sb.append("</tr></table>");
    }

    private void appendPayslipInfo(StringBuilder sb, Payslip slip, String lang) {
        sb.append("<div class=\"sec-h\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SEC_STAFF_INFO))).append("</div>");
        sb.append("<table class=\"info\">");
        appendInfoRow(sb, PayrollI18n.t(lang, PayrollI18n.Key.LBL_FULL_NAME), nvl(slip.staffName(), "—"),
                PayrollI18n.t(lang, PayrollI18n.Key.LBL_POSITION), nvl(slip.position(), "—"));
        appendInfoRow(sb, PayrollI18n.t(lang, PayrollI18n.Key.LBL_EMAIL), nvl(slip.staffEmail(), "—"),
                PayrollI18n.t(lang, PayrollI18n.Key.LBL_PHONE), nvl(slip.staffPhone(), "—"));
        sb.append("</table>");
    }

    private void appendInfoRow(StringBuilder sb, String l1, String v1, String l2, String v2) {
        sb.append("<tr>")
                .append("<td class=\"lbl\">").append(esc(l1)).append("</td><td class=\"val\">").append(esc(v1)).append("</td>")
                .append("<td class=\"lbl\">").append(esc(l2)).append("</td><td class=\"val\">").append(esc(v2)).append("</td>")
                .append("</tr>");
    }

    private void appendPayslipItems(StringBuilder sb, Payslip slip, String lang) {
        List<ItemView> earnings = slip.items().stream()
                .filter(i -> i.itemType() != PayrollItemType.DEDUCTION).toList();
        List<ItemView> deductions = slip.items().stream()
                .filter(i -> i.itemType() == PayrollItemType.DEDUCTION).toList();

        sb.append("<div class=\"sec-h\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.SEC_ITEMS))).append("</div>");
        sb.append("<table class=\"tbl\"><thead><tr>")
                .append("<th class=\"l\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.COL_ITEM))).append("</th>")
                .append("<th class=\"l\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.COL_TYPE))).append("</th>")
                .append("<th class=\"l\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.COL_NOTE))).append("</th>")
                .append("<th class=\"r\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.COL_AMOUNT))).append("</th>")
                .append("</tr></thead><tbody>");

        appendItemGroup(sb, PayrollI18n.t(lang, PayrollI18n.Key.GRP_EARNINGS), earnings, false, lang);
        appendTotalRow(sb, PayrollI18n.t(lang, PayrollI18n.Key.TOTAL_EARNINGS), slip.gross(), slip.currency(), false);

        if (!deductions.isEmpty()) {
            appendItemGroup(sb, PayrollI18n.t(lang, PayrollI18n.Key.GRP_DEDUCTIONS), deductions, true, lang);
            appendTotalRow(sb, PayrollI18n.t(lang, PayrollI18n.Key.TOTAL_DEDUCTIONS), slip.deduction(), slip.currency(), true);
        }

        sb.append("<tr class=\"net\"><td colspan=\"3\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.NET_PAY))).append("</td><td class=\"r\">")
                .append(money(slip.net())).append(" ").append(esc(slip.currency()))
                .append("</td></tr>");
        sb.append("</tbody></table>");
    }

    private void appendItemGroup(StringBuilder sb, String title, List<ItemView> items, boolean negative, String lang) {
        sb.append("<tr class=\"grp\"><td colspan=\"4\">").append(esc(title)).append("</td></tr>");
        if (items.isEmpty()) {
            sb.append("<tr><td colspan=\"4\" class=\"muted\">").append(esc(PayrollI18n.t(lang, PayrollI18n.Key.EMPTY_GROUP))).append("</td></tr>");
            return;
        }
        for (ItemView item : items) {
            // BASE không đi qua addItem() (bị chặn — chỉ generatePeriod() tự sinh), nên
            // label lưu DB (nếu có, kể cả bản ghi cũ hardcode "Lương cứng") không phải do
            // người dùng đặt tên riêng — luôn dịch theo lang, bỏ qua giá trị đã lưu.
            String label = item.itemType() != PayrollItemType.BASE && isFilled(item.label())
                    ? item.label() : PayrollI18n.itemTypeLabel(lang, item.itemType());
            sb.append("<tr>")
                    .append("<td>").append(esc(label)).append("</td>")
                    .append("<td class=\"muted\">").append(esc(PayrollI18n.itemTypeLabel(lang, item.itemType()))).append("</td>")
                    .append("<td class=\"muted\">").append(esc(nvl(item.note(), ""))).append("</td>")
                    .append("<td class=\"r\">").append(negative ? "-" : "")
                    .append(money(item.amount() != null ? item.amount().abs() : null)).append("</td>")
                    .append("</tr>");
        }
    }

    private void appendTotalRow(StringBuilder sb, String label, BigDecimal amount, String currency, boolean negative) {
        sb.append("<tr class=\"sub\"><td colspan=\"3\">").append(esc(label)).append("</td>")
                .append("<td class=\"r\">").append(negative ? "-" : "").append(money(amount))
                .append(" ").append(esc(currency)).append("</td></tr>");
    }

    private String payslipCss() {
        return "@page{size:A4 portrait;margin:1.4cm;}"
                // WHY: xem javadoc renderPayslipHtml — thiếu dòng này là chữ Việt vỡ thành "#".
                + "body{font-family:'DejaVu Sans',Arial,sans-serif;color:#1f2937;font-size:10.5px;margin:0;}"
                + ".hdr{width:100%;border-collapse:collapse;border-bottom:3px solid " + INK + ";margin-bottom:14px;}"
                + ".hdr td{vertical-align:top;padding-bottom:10px;}"
                + ".hdr-right{text-align:right;white-space:nowrap;}"
                + ".logo{max-height:46px;margin-bottom:6px;}"
                + ".center-name{font-size:14px;font-weight:bold;color:#111827;}"
                + ".center-meta{font-size:9.5px;color:#6b7280;margin-top:2px;}"
                + ".banner{display:inline-block;background:" + INK + ";color:#fff;font-size:16px;font-weight:bold;"
                + "letter-spacing:1px;padding:6px 14px;border-radius:5px;}"
                + ".period{font-size:10px;color:#6b7280;margin-top:4px;}"
                + ".sec-h{font-weight:bold;color:" + INK + ";border-bottom:1px solid #e5e7eb;"
                + "padding-bottom:3px;margin:16px 0 6px;font-size:11.5px;}"
                + ".info{width:100%;border-collapse:collapse;table-layout:fixed;}"
                + ".info td{padding:4px 6px;border-bottom:1px solid #f3f4f6;}"
                + ".info .lbl{width:16%;color:#6b7280;font-size:9.5px;text-transform:uppercase;letter-spacing:.4px;}"
                + ".info .val{width:34%;font-weight:bold;color:#111827;}"
                + ".tbl{width:100%;border-collapse:collapse;table-layout:fixed;}"
                + ".tbl th{background:#f3f4f6;color:#374151;font-size:9px;text-transform:uppercase;"
                + "letter-spacing:.4px;padding:5px 6px;border-bottom:1px solid #e5e7eb;}"
                + ".tbl td{padding:5px 6px;border-bottom:1px solid #f3f4f6;word-wrap:break-word;}"
                + ".tbl .l{text-align:left;}.tbl .r{text-align:right;}"
                + ".tbl th.r{text-align:right;}"
                + ".grp td{background:#fafafa;font-weight:bold;color:" + INK + ";font-size:9.5px;"
                + "text-transform:uppercase;letter-spacing:.4px;}"
                + ".sub td{font-weight:bold;background:#fcfcfc;}"
                + ".net td{background:" + INK + ";color:#fff;font-weight:bold;font-size:12px;padding:8px 6px;}"
                + ".muted{color:#9ca3af;}"
                + ".sign{margin-top:28px;}"
                + ".sign-tbl{width:100%;border-collapse:collapse;table-layout:fixed;text-align:center;}"
                + ".sign-tbl td{font-weight:bold;font-size:10px;padding-bottom:52px;}"
                + ".sign-line{font-weight:normal;font-size:9px;color:#9ca3af;margin-top:2px;}"
                + ".foot{padding-top:8px;border-top:1px solid #e5e7eb;font-size:8.5px;color:#9ca3af;text-align:center;}";
    }

    /** yyyy-MM-dd (luôn mùng 1) → "MM/yyyy" — người đọc phiếu chỉ quan tâm tháng. */
    private static String formatPeriod(LocalDate period) {
        return period == null ? "" : String.format("%02d/%d", period.getMonthValue(), period.getYear());
    }

    private static String money(BigDecimal v) {
        return MONEY.format(v != null ? v : BigDecimal.ZERO);
    }

    private static boolean isFilled(String s) {
        return s != null && !s.isBlank();
    }

    private static String nvl(String s, String fallback) {
        return isFilled(s) ? s : fallback;
    }

    private static String esc(String s) {
        return PdfRenderSupport.esc(s);
    }

    private String resolvePartnerCountry(Integer rootPartnerId) {
        return partnerRepository.findById(rootPartnerId).map(Partner::getCountry).orElse(null);
    }

    /** Khoá nhận diện một người: id đơn lẻ không đủ vì staff và teacher đánh số độc lập. */
    private record SubjectKey(PayrollSubjectType type, Integer id) {}

    private static CompensationView toCompensationView(StaffCompensation c, String staffName,
                                                       List<CompensationAllowance> allowances) {
        return new CompensationView(c.getId(), c.getStaffId(), c.getSubjectType(), staffName,
                c.getEffectiveFrom(), c.getEffectiveTo(), c.getBaseAmount(), c.getCurrency(), c.getNote(),
                allowances.stream()
                        .map(a -> new AllowanceView(a.getId(), a.getItemType(), a.getLabel(), a.getAmount()))
                        .toList(),
                c.getPayType() == null ? PayrollPayType.MONTHLY : c.getPayType());
    }

    private Map<Integer, List<CompensationAllowance>> allowancesByCompensation(List<StaffCompensation> comps) {
        if (comps.isEmpty()) return Map.of();
        Map<Integer, List<CompensationAllowance>> out = new HashMap<>();
        for (CompensationAllowance a : allowanceRepository.findByCompensationIdInOrderByIdAsc(
                comps.stream().map(StaffCompensation::getId).toList())) {
            out.computeIfAbsent(a.getCompensationId(), k -> new ArrayList<>()).add(a);
        }
        return out;
    }

    /** Tên người thao tác cho timeline; user đã xoá → "#id" thay vì null để UI không trống. */
    private String userName(Integer userId) {
        if (userId == null) return null;
        return userRepository.findById(userId)
                .map(u -> u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername())
                .orElse("#" + userId);
    }

    private static ItemView toItemView(PayrollItem item, String staffName) {
        return new ItemView(item.getId(), item.getStaffId(), item.getSubjectType(), staffName,
                item.getItemType(), item.getLabel(), item.getAmount(), item.getNote(),
                item.getItemType() != PayrollItemType.BASE && item.getAllowanceId() == null && item.getRuleId() == null && item.getSourceRefId() == null);
    }

    private PeriodSummary toPeriodSummary(PayrollPeriod p) {
        return new PeriodSummary(p.getId(), p.getPeriod(), p.getStatus(), p.getCurrency(),
                p.getTotalGross(), p.getTotalDeduction(), p.getTotalNet(), p.getStaffCount(),
                p.getLockedAt(), userName(p.getLockedBy()),
                p.getApprovedAt(), userName(p.getApprovedBy()),
                p.getPaidAt(), userName(p.getPaidBy()));
    }

    private static LocalDate parsePeriod(String period) {
        try {
            return YearMonth.parse(period).atDay(1);
        } catch (DateTimeParseException e) {
            throw new BusinessException("period must be in yyyy-MM format: " + period);
        }
    }

    private static LocalDate parseDateOrToday(String date) {
        if (date == null || date.isBlank()) return LocalDate.now();
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BusinessException("effectiveFrom must be in yyyy-MM-dd format: " + date);
        }
    }

    /** Gộp các PayrollItem của một staff thành 1 StaffRow — dựng dần vì record không mutable. */
    private static final class RowAccumulator {
        private final Integer staffId;
        private final PayrollSubjectType subjectType;
        private final Integer branchId;
        private final String branchName;
        private final String staffName;
        private final String position;
        private BigDecimal base = BigDecimal.ZERO;
        private BigDecimal allowance = BigDecimal.ZERO;
        private BigDecimal commission = BigDecimal.ZERO;
        private BigDecimal bonus = BigDecimal.ZERO;
        private BigDecimal deduction = BigDecimal.ZERO;
        private BigDecimal adjustment = BigDecimal.ZERO;
        private PayrollPayType payType;
        private BigDecimal unitRate;
        private BigDecimal workUnits;

        private final LocalDateTime paidAt;

        RowAccumulator(Integer staffId, PayrollSubjectType subjectType, Integer branchId, String branchName,
                       String staffName, String position, LocalDateTime paidAt) {
            this.paidAt = paidAt;
            this.staffId = staffId;
            this.subjectType = subjectType;
            this.branchId = branchId;
            this.branchName = branchName;
            this.staffName = staffName;
            this.position = position;
        }

        void add(PayrollItem item) {
            BigDecimal amount = item.getAmount();
            switch (item.getItemType()) {
                case BASE -> {
                    base = base.add(amount);
                    payType = item.getPayType();
                    unitRate = item.getBaseAmount();
                    workUnits = item.getWorkUnits();
                }
                case ALLOWANCE -> allowance = allowance.add(amount);
                case COMMISSION -> commission = commission.add(amount);
                case BONUS -> bonus = bonus.add(amount);
                case DEDUCTION -> deduction = deduction.add(amount.abs());
                case ADJUSTMENT -> adjustment = adjustment.add(amount);
            }
        }

        StaffRow build() {
            BigDecimal net = base.add(allowance).add(commission).add(bonus).add(adjustment).subtract(deduction);
            return new StaffRow(staffId, subjectType, branchId, branchName, staffName, position,
                    base, allowance, commission, bonus, deduction, adjustment, net,
                    payType, unitRate, workUnits, paidAt);
        }
    }
}
