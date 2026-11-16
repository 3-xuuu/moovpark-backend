package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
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
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyPeriod;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollSubject;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyAdvance;
import com.moovpark.moovparkbackend.models.PayrollAdvance;
import com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus;
import com.moovpark.moovparkbackend.repositories.PayrollAdvanceRepository;
import com.moovpark.moovparkbackend.services.TenantClock;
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
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import com.moovpark.moovparkbackend.repositories.StaffCompensationRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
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
import java.time.format.DateTimeFormatter;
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
    private final DelegationGuard delegationGuard;
    private final RenewalCommissionService renewalCommissionService;
    private final CompensationAllowanceRepository allowanceRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final PayrollPayoutRepository payoutRepository;
    private final PayrollDeductionRuleRepository ruleRepository;
    private final PayrollAuditRepository auditRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final com.moovpark.moovparkbackend.services.PayrollSessionService payrollSessionService;
    private final TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    private final com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator quotaValidator;
    private final PayrollAdvanceRepository advanceRepository;
    private final TenantClock clock;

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

    /**
     * Chủ thể mà ĐƠN VỊ {@code unit} trả lương — dùng khi tạo quan hệ tiền mới (ký hợp đồng,
     * thêm dòng). Ngoài phạm vi thì coi như không tồn tại (404).
     *
     * <p>P4.10: chi nhánh tự chạy lương chỉ chạm nhân viên của chính nó và giáo viên dạy ở
     * nó; trụ sở không chạm nhân viên của chi nhánh đã tự trả — tiền của họ không còn đi
     * qua bảng lương trụ sở.</p>
     */
    private Subject requireSubject(PayrollSubjectType type, Integer id, PayrollUnit unit) {
        Subject subject = findSubjectInTree(type, id, unit.rootId());
        if (!pays(unit, subject)) {
            throw new ResourceNotFoundException(
                    (subject.type() == PayrollSubjectType.TEACHER ? "Teacher" : "Staff") + " not found: " + id);
        }
        return subject;
    }

    /** Đơn vị có trả lương cho chủ thể này không (xem {@link #requireSubject}). */
    private boolean pays(PayrollUnit unit, Subject subject) {
        if (subject.type() == PayrollSubjectType.TEACHER) {
            return unit.paysTeacher(subject.id(), unit.isRoot() ? Set.of() : teacherIdsAt(unit.nodeId()));
        }
        return unit.paysStaffAt(subject.branchId());
    }

    /**
     * Giáo viên mà chi nhánh được ký/ghi lương: đang được phân công dạy ở chi nhánh, hoặc đã
     * có hợp đồng với chi nhánh — hết phân công vẫn phải đóng được hợp đồng và trả nốt.
     */
    private Set<Integer> teacherIdsAt(Integer branchId) {
        Set<Integer> ids = new java.util.HashSet<>();
        teacherZoneAssignmentRepository.findByZoneIdAndStatus(branchId, AssignmentStatus.ACTIVE)
                .forEach(a -> ids.add(a.getTeacherId()));
        compensationRepository.findByPartnerIdOrderByEffectiveFromDesc(branchId).stream()
                .filter(c -> c.getSubjectType() == PayrollSubjectType.TEACHER)
                .forEach(c -> ids.add(c.getStaffId()));
        return ids;
    }

    /**
     * Chủ thể nằm trong cây tenant của {@code rootId}, nếu không coi như không tồn tại. Chỉ
     * dùng để ĐỌC hoặc thao tác trên dòng ĐÃ CÓ trong kỳ: kỳ cũ của trụ sở vẫn phải chi được
     * cho nhân viên chi nhánh dù sau đó chi nhánh bật tự chạy lương.
     */
    private Subject findSubjectInTree(PayrollSubjectType type, Integer id, Integer rootId) {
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

    /** Chủ thể có thuộc cây tenant của đơn vị đã trả lương kỳ này không (kỳ có thể của chi nhánh). */
    private boolean belongsToTree(Subject subject, Integer periodPartnerId) {
        Integer rootId = rootOf(periodPartnerId);
        if (subject.type() == PayrollSubjectType.TEACHER) {
            return rootId.equals(subject.rootId());
        }
        return staffRepository.findByIdAndRootScopeWithUser(subject.id(), rootId).isPresent();
    }

    /**
     * Chủ thể ĐANG HOẠT ĐỘNG mà đơn vị trả lương — nguồn sinh dòng BASE khi tạo kỳ. Giáo viên
     * ở root: cả pool (dòng BASE chỉ sinh khi có hợp đồng với chính root), trừ giáo viên của đối
     * tác (P4.3 — {@code partnerOnlyTeacherIds}).
     */
    private List<Subject> activeSubjects(PayrollUnit unit) {
        Set<Integer> branchTeachers = unit.isRoot() ? Set.of() : teacherIdsAt(unit.nodeId());
        return allSubjects(unit.rootId()).stream()
                .filter(Subject::active)
                .filter(s -> s.type() == PayrollSubjectType.TEACHER
                        ? unit.paysTeacher(s.id(), branchTeachers)
                        : unit.paysStaffAt(s.branchId()))
                .toList();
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

    private Map<SubjectKey, Subject> subjectsByKey(Integer rootId) {
        Map<SubjectKey, Subject> byKey = new LinkedHashMap<>();
        for (Subject subject : allSubjects(rootId)) {
            byKey.put(new SubjectKey(subject.type(), subject.id()), subject);
        }
        return byKey;
    }

    /**
     * Hợp đồng đang mở mà ĐƠN VỊ này trả: nhân viên do đơn vị trả (hợp đồng ký ở đâu trong
     * cây cũng được — nó đi theo người) + giáo viên ký với chính đơn vị.
     */
    private List<StaffCompensation> openContractsPaidBy(PayrollUnit unit, Map<SubjectKey, Subject> subjectByKey) {
        return compensationRepository.findByPartnerIdInOrderByEffectiveFromDesc(unit.treeIds()).stream()
                .filter(c -> c.getEffectiveTo() == null)
                .filter(c -> {
                    if (c.getSubjectType() == PayrollSubjectType.TEACHER) {
                        return unit.nodeId().equals(c.getPartnerId());
                    }
                    Subject subject = subjectByKey.get(new SubjectKey(c.getSubjectType(), c.getStaffId()));
                    // Hồ sơ đã xoá: trước đây root vẫn liệt kê — giữ nguyên ở root, chi nhánh bỏ qua.
                    return subject != null ? unit.paysStaffAt(subject.branchId()) : unit.isRoot();
                })
                .toList();
    }

    /** Node ghi vào {@code payroll_items.partner_id} — chi phí lương theo chi nhánh ở Ma trận CEO. */
    private static Integer itemNode(PayrollUnit unit, Subject subject) {
        return unit.isRoot() ? subject.branchId() : unit.nodeId();
    }

    // ─────────────────────────── Hợp đồng lương ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PayrollSubject> payrollSubjects(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        // WHY activeSubjects: đúng tập setCompensation nhận (requireSubject → pays), trừ người đã
        // nghỉ — danh sách chọn không được đưa ra người mà ký vào là BE trả 404.
        Map<Integer, String> nodeNames = partnerRepository.findAllById(unit.treeIds()).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        return activeSubjects(unit).stream()
                .map(s -> {
                    // Giáo viên thuộc pool root, không gắn node nào — Subject.branchId của họ là root.
                    Integer node = s.type() == PayrollSubjectType.STAFF ? s.branchId() : null;
                    return new PayrollSubject(s.id(), s.type(), s.name(), s.position(),
                            node, node == null ? null : nodeNames.get(node));
                })
                .sorted(Comparator.comparing(PayrollSubject::subjectType)
                        .thenComparing(PayrollSubject::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    @Override
    @Transactional
    public CompensationView setCompensation(User caller, SetCompensationRequest request) {
        PayrollScope scope = requireManagerWithPlan(caller);
        PayrollUnit unit = scope.unit();
        PayrollSubjectType type = subjectTypeOrStaff(request.subjectType());
        Subject subject = requireSubject(type, request.staffId(), unit);

        LocalDate from = parseDateOrToday(request.effectiveFrom());
        // Đóng hợp đồng đang mở (nếu có) tại đúng ngày hợp đồng mới bắt đầu —
        // KHÔNG update baseAmount của dòng cũ, chỉ set effectiveTo.
        // P4.10: nhân viên — đóng hợp đồng mở ở BẤT KỲ đơn vị nào trong cây (hợp đồng đi theo
        //   người: chi nhánh vừa bật tự chạy lương ký lại thì hợp đồng trụ sở ký trước đóng lại);
        //   giáo viên — chỉ đóng hợp đồng với chính đơn vị này, hợp đồng ở chi nhánh khác giữ nguyên.
        for (StaffCompensation open : compensationRepository.findBySubjectTypeAndStaffIdAndPartnerIdInAndEffectiveToIsNull(
                type, subject.id(), unit.contractUnitsFor(type))) {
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
        }

        PayrollPayType payType = request.payType() == null ? PayrollPayType.MONTHLY : request.payType();
        if (payType == PayrollPayType.PER_SESSION && type != PayrollSubjectType.TEACHER) {
            throw new BusinessException("Per-session pay only applies to teachers (who have teaching schedules to count sessions).");
        }
        String currency = CurrencyResolver.fromCountry(resolvePartnerCountry(unit.nodeId()));
        StaffCompensation created = compensationRepository.save(StaffCompensation.builder()
                .partnerId(unit.nodeId())
                .staffId(subject.id())
                .subjectType(type)
                .effectiveFrom(from)
                .baseAmount(request.baseAmount())
                .payType(payType)
                .currency(currency)
                .note(request.note())
                .createdBy(caller.getId())
                .build());
        audit(unit.nodeId(), null, null, "CONTRACT_SIGNED", caller,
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
    @Transactional
    public boolean openTeacherContract(Integer rootId, Integer teacherId, BigDecimal ratePerSession, Integer teachingNodeId) {
        if (ratePerSession == null || ratePerSession.signum() <= 0) {
            throw new BusinessException("The pay per session must be greater than 0.");
        }
        PayrollUnit rootUnit = unitOf(rootId);
        // Chi nhánh tự chạy lương nằm ngoài coveredNodeIds của trụ sở, và hợp đồng giáo viên chỉ đọc theo đúng đơn vị trả lương:
        // ký ở trụ sở thì buổi dạy ở chi nhánh đó không vào lương và không ứng được cho ai.
        boolean branchPaysItself = teachingNodeId != null && rootUnit.selfPaidBranchIds().contains(teachingNodeId);
        PayrollUnit unit = branchPaysItself ? unitOf(teachingNodeId) : rootUnit;
        // Chi nhánh: giáo viên mới tuyển chưa được phân công ở đó (pays() sẽ từ chối), nên chỉ cần thuộc cây trung tâm.
        Subject subject = branchPaysItself
                ? findSubjectInTree(PayrollSubjectType.TEACHER, teacherId, rootId)
                : requireSubject(PayrollSubjectType.TEACHER, teacherId, unit);
        if (!compensationRepository.findBySubjectTypeAndStaffIdAndPartnerIdInAndEffectiveToIsNull(
                PayrollSubjectType.TEACHER, subject.id(), unit.contractUnitsFor(PayrollSubjectType.TEACHER)).isEmpty()) {
            return false;
        }
        String currency = CurrencyResolver.fromCountry(resolvePartnerCountry(unit.nodeId()));
        LocalDate from = LocalDate.now();
        compensationRepository.save(StaffCompensation.builder()
                .partnerId(unit.nodeId()).staffId(subject.id()).subjectType(PayrollSubjectType.TEACHER)
                .effectiveFrom(from).baseAmount(ratePerSession).payType(PayrollPayType.PER_SESSION)
                .currency(currency).note("Created when hired through Talent").build());
        audit(unit.nodeId(), null, null, "CONTRACT_SIGNED", null,
                "TEACHER#" + subject.id() + " " + subject.name() + ": PER_SESSION " + ratePerSession + " " + currency
                        + " từ " + from + " (Hired qua Talent)");
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> compensationHistory(User caller, Integer staffId, PayrollSubjectType subjectType) {
        PayrollUnit unit = requireManager(caller).unit();
        PayrollSubjectType type = subjectTypeOrStaff(subjectType);
        Subject subject = requireSubject(type, staffId, unit);
        List<StaffCompensation> comps = compensationRepository
                .findBySubjectTypeAndStaffIdAndPartnerIdInOrderByEffectiveFromDesc(type, staffId, unit.contractUnitsFor(type));
        Map<Integer, List<CompensationAllowance>> allowances = allowancesByCompensation(comps);
        return comps.stream()
                .map(c -> toCompensationView(c, subject.name(), allowances.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompensationView> currentCompensations(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        // Tên tra theo (subjectType, id): staff #5 và teacher #5 là hai người khác nhau.
        Map<SubjectKey, Subject> subjectByKey = subjectsByKey(unit.rootId());
        List<StaffCompensation> open = openContractsPaidBy(unit, subjectByKey);
        Map<Integer, List<CompensationAllowance>> allowances = allowancesByCompensation(open);
        return open.stream()
                .map(c -> {
                    Subject subject = subjectByKey.get(new SubjectKey(c.getSubjectType(), c.getStaffId()));
                    return toCompensationView(c, subject == null ? null : subject.name(),
                            allowances.getOrDefault(c.getId(), List.of()));
                })
                .toList();
    }

    // ─────────────────────────── Kỳ lương ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PeriodSummary> listPeriods(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        // Root thấy kỳ của mình + kỳ của mọi chi nhánh (để duyệt); chi nhánh chỉ thấy kỳ của nó.
        List<PayrollPeriod> periods = unit.isRoot()
                ? periodRepository.findByPartnerIdInOrderByPeriodDesc(unit.treeIds())
                : periodRepository.findByPartnerIdOrderByPeriodDesc(unit.nodeId());
        return periods.stream()
                .map(p -> toPeriodSummary(p, unit))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal renewalCommissionPercent(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        return partnerRepository.findById(unit.rootId())
                .map(Partner::getRenewalCommissionPercent)
                .orElse(BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public BigDecimal setRenewalCommissionPercent(User caller, BigDecimal percent) {
        PayrollUnit unit = requireManagerWithPlan(caller).unit();
        // Chính sách cả chuỗi (RenewalCommissionService đọc tỷ lệ ở root cho mọi kỳ).
        if (!unit.isRoot()) {
            throw new ForbiddenException("The renewal commission rate is set by the headquarters for the whole chain.");
        }
        if (percent == null || percent.signum() < 0 || percent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException("Commission rate must be between 0 and 100.");
        }
        Partner root = partnerRepository.findById(unit.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + unit.rootId()));
        // Chi doi chinh sach cho cac ky sinh SAU DAY: dong da ghi giu nguyen
        // rule_percent snapshot cua no, nen ky cu khong bi tinh lai.
        root.setRenewalCommissionPercent(percent);
        partnerRepository.save(root);
        return percent;
    }

    @Override
    @Transactional
    public PeriodDetail generatePeriod(User caller, GeneratePeriodRequest request) {
        PayrollUnit unit = requireManagerWithPlan(caller).unit();
        LocalDate period = parsePeriod(request.period());

        PayrollPeriod payrollPeriod = periodRepository.findByPartnerIdAndPeriod(unit.nodeId(), period)
                .orElseGet(() -> periodRepository.save(PayrollPeriod.builder()
                        .partnerId(unit.nodeId())
                        .period(period)
                        .currency(CurrencyResolver.fromCountry(resolvePartnerCountry(unit.nodeId())))
                        .status(PayrollPeriodStatus.DRAFT)
                        .createdBy(caller.getId())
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
        // Buổi dạy / khoản thu mà kỳ này trả: root → root + chi nhánh chưa tự chạy lương.
        List<Integer> coveredNodeIds = unit.coveredNodeIds();
        List<PayrollDeductionRule> activeRules = ruleRepository.findByPartnerIdAndIsActiveTrueOrderByIdAsc(unit.nodeId());
        List<Subject> subjects = activeSubjects(unit);
        // Nạp trước theo lô cho cả kỳ (trước: 4–6 câu cho MỖI người): dòng BASE đã có, hợp đồng hiệu lực,
        // phụ cấp của hợp đồng, số buổi dạy. Vòng lặp chỉ ghi dòng của chính người đó nên dữ liệu nạp trước
        // không bị vòng sau làm cũ; dòng BASE vừa tạo/xoá được cập nhật lại vào map.
        Map<SubjectKey, List<PayrollItem>> basesBySubject = new HashMap<>();
        for (PayrollItem i : itemRepository.findByPeriodIdAndItemType(payrollPeriod.getId(), PayrollItemType.BASE)) {
            basesBySubject.computeIfAbsent(new SubjectKey(i.getSubjectType(), i.getStaffId()), k -> new ArrayList<>()).add(i);
        }
        Map<SubjectKey, List<StaffCompensation>> compsBySubject = new HashMap<>();
        for (PayrollSubjectType type : PayrollSubjectType.values()) {
            List<Integer> ids = subjects.stream().filter(sub -> sub.type() == type).map(Subject::id).distinct().toList();
            if (ids.isEmpty()) continue;
            for (StaffCompensation c : compensationRepository.findEffectiveAtForStaffIn(
                    type, ids, unit.contractUnitsFor(type), asOf)) {
                compsBySubject.computeIfAbsent(new SubjectKey(type, c.getStaffId()), k -> new ArrayList<>()).add(c);
            }
        }
        List<Integer> compIds = compsBySubject.values().stream().flatMap(List::stream).map(StaffCompensation::getId).toList();
        Map<Integer, List<CompensationAllowance>> allowancesByComp = compIds.isEmpty() ? Map.of()
                : allowanceRepository.findByCompensationIdInOrderByIdAsc(compIds).stream()
                        .collect(Collectors.groupingBy(CompensationAllowance::getCompensationId));
        List<Integer> teacherIds = subjects.stream().filter(sub -> sub.type() == PayrollSubjectType.TEACHER)
                .map(Subject::id).distinct().toList();
        // A10-01/Q16: chỉ trả buổi đã kết thúc và có check-in (hoặc được học vụ xác nhận), không trả theo lịch.
        Map<Integer, Long> taughtByTeacher = payrollSessionService.paidSessions(
                unit.rootId(), unit.nodeId(), teacherIds, coveredNodeIds, period, asOf);
        for (Subject subject : subjects) {
            SubjectKey subjectKey = new SubjectKey(subject.type(), subject.id());
            Optional<PayrollItem> existingBase = single(basesBySubject.get(subjectKey));
            Optional<StaffCompensation> effective = single(compsBySubject.get(subjectKey));

            // Giáo viên có buổi dạy ở đơn vị này mà chưa ký với đơn vị → không có dòng BASE.
            // Báo ra, vì sau P4.10 hợp đồng trụ sở không trả buổi dạy ở chi nhánh tự chạy lương.
            if (effective.isEmpty() && subject.type() == PayrollSubjectType.TEACHER) {
                long taught = taughtByTeacher.getOrDefault(subject.id(), 0L);
                if (taught > 0) {
                    warnings.add(subject.name() + ": taught " + taught
                            + " session(s) here but has no salary contract with this unit — not paid.");
                }
            }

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
                for (CompensationAllowance a : allowancesByComp.getOrDefault(effective.get().getId(), List.of())) {
                    wantedAllowanceIds.add(a.getId());
                    PayrollItem existing = recurringByAllowance.remove(a.getId());
                    if (existing == null) {
                        itemRepository.save(PayrollItem.builder()
                                .periodId(payrollPeriod.getId())
                                .partnerId(itemNode(unit, subject))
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
                    long sessions = taughtByTeacher.getOrDefault(subject.id(), 0L);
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
                    basesBySubject.remove(subjectKey);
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
                PayrollItem created = itemRepository.save(PayrollItem.builder()
                        .periodId(payrollPeriod.getId())
                        .partnerId(itemNode(unit, subject))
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
                basesBySubject.put(subjectKey, new ArrayList<>(List.of(created)));
            }

            // Khấu trừ theo quy tắc % lương cứng của ĐƠN VỊ (P4.10: mỗi chi nhánh tự đặt) — 1 dòng/quy tắc/người/kỳ.
            for (PayrollDeductionRule rule : activeRules) {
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
                            .partnerId(itemNode(unit, subject))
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

        settleAdvances(payrollPeriod, unit, subjects, caller);

        // Dòng cố định còn lại = hợp đồng cũ đã đóng / người đã nghỉ → không còn căn cứ.
        recurringByAllowance.values().forEach(itemRepository::delete);

        // Hoa hồng tái tục tính Ở ĐÂY chứ không phải lúc phụ huynh trả tiền — xem
        // RenewalCommissionService để biết vì sao. Chạy TRƯỚC recomputeTotals để
        // tổng của kỳ bao gồm luôn các dòng vừa sinh.
        renewalCommissionService.accrueFor(payrollPeriod, coveredNodeIds);

        recomputeTotals(payrollPeriod);
        audit(unit.nodeId(), payrollPeriod.getId(), null, isNew ? "PERIOD_CREATED" : "PERIOD_RESYNCED", caller,
                periodLabel(payrollPeriod) + " — " + payrollPeriod.getStaffCount() + " người, net " + MONEY.format(payrollPeriod.getTotalNet()));
        return buildPeriodDetail(payrollPeriod, unit, warnings, null);
    }

    private record RuleKey(Integer ruleId, PayrollSubjectType type, Integer staffId) {}

    /**
     * Khoản ứng lương đã chi của đơn vị thành dòng khấu trừ trong kỳ (mỗi khoản một dòng, {@code source_ref_id} = id khoản ứng),
     * để lương thực nhận cuối tháng không trả lại phần giáo viên đã nhận trước. Khoản chi sau khi kỳ tháng đó đã khoá thì rơi vào
     * kỳ kế tiếp (lọc {@code period <= kỳ này} và chưa gắn kỳ nào).
     */
    private void settleAdvances(PayrollPeriod payrollPeriod, PayrollUnit unit, List<Subject> subjects, User caller) {
        Map<Long, PayrollItem> existing = new HashMap<>();
        for (PayrollItem i : itemRepository.findByPeriodIdAndSourceType(payrollPeriod.getId(), ADVANCE_SOURCE)) {
            existing.put(i.getSourceRefId(), i);
        }
        Map<Integer, Subject> teachers = subjects.stream().filter(s -> s.type() == PayrollSubjectType.TEACHER)
                .collect(Collectors.toMap(Subject::id, s -> s, (a, b) -> a));
        String label = PayrollI18n.t(resolveLang(unit.nodeId()), PayrollI18n.Key.ITEM_PAY_ADVANCE);
        for (PayrollAdvance advance : advanceRepository.findToSettle(unit.nodeId(), payrollPeriod.getPeriod(), payrollPeriod.getId())) {
            if (!payrollPeriod.getCurrency().equals(advance.getCurrency())) continue;
            if (existing.remove(advance.getId().longValue()) == null) {
                Subject teacher = teachers.get(advance.getTeacherId());
                itemRepository.save(PayrollItem.builder()
                        .periodId(payrollPeriod.getId())
                        .partnerId(teacher != null ? itemNode(unit, teacher) : unit.nodeId())
                        .staffId(advance.getTeacherId())
                        .subjectType(PayrollSubjectType.TEACHER)
                        .itemType(PayrollItemType.DEDUCTION)
                        .label(label + " " + advance.getDecidedAt().toLocalDate().format(DateTimeFormatter.ofPattern("dd/MM")))
                        .amount(advance.getAmount())
                        .currency(advance.getCurrency())
                        .sourceType(ADVANCE_SOURCE)
                        .sourceRefId(advance.getId().longValue())
                        .createdBy(caller.getId())
                        .build());
            }
            if (!payrollPeriod.getId().equals(advance.getSettledPeriodId())) {
                advance.setSettledPeriodId(payrollPeriod.getId());
                advanceRepository.save(advance);
            }
        }
        existing.values().forEach(itemRepository::delete);
    }

    private static final String ADVANCE_SOURCE = "PAY_ADVANCE";

    /** Như Optional của query đơn: 0 dòng → empty, 1 dòng → giá trị, nhiều dòng → lỗi như Spring Data. */
    private static <T> Optional<T> single(List<T> rows) {
        if (rows == null || rows.isEmpty()) return Optional.empty();
        if (rows.size() > 1) throw new org.springframework.dao.IncorrectResultSizeDataAccessException(1, rows.size());
        return Optional.of(rows.get(0));
    }

    private static boolean ruleApplies(PayrollDeductionRule rule, PayrollSubjectType type) {
        String scope = rule.getAppliesTo() == null ? "ALL" : rule.getAppliesTo();
        return "ALL".equals(scope) || scope.equals(type.name());
    }

    // ─────────────────────────── Chi trả từng người ───────────────────────────

    @Override
    @Transactional
    public PeriodDetail recordPayout(User caller, Integer periodId, PayoutRequest request) {
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
        if (period.getStatus() != PayrollPeriodStatus.APPROVED) {
            throw new BusinessException("Payouts can only be recorded once the period is approved (APPROVED).");
        }
        PayrollSubjectType type = subjectTypeOrStaff(request.subjectType());
        Subject subject = findSubjectInTree(type, request.staffId(), scope.unit().rootId());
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
        return buildPeriodDetail(period, scope.unit());
    }

    // ─────────────────────────── Ứng lương theo buổi ───────────────────────────

    private static final List<PayrollAdvanceStatus> ADVANCE_COUNTED = List.of(PayrollAdvanceStatus.REQUESTED, PayrollAdvanceStatus.PAID);

    /** Phần đã kiếm trong tháng của một hợp đồng trả theo buổi, theo giờ của đơn vị ký hợp đồng. */
    private record Earned(LocalDate period, long sessions, BigDecimal earned, BigDecimal advanced, boolean pending) {
        BigDecimal available() {
            return earned.subtract(advanced).max(BigDecimal.ZERO);
        }
    }

    /** Hợp đồng trả theo buổi đang mở của giáo viên; nhiều đơn vị cùng ký thì lấy hợp đồng ký sớm nhất. */
    private Optional<StaffCompensation> perSessionContract(Subject self) {
        if (self.type() != PayrollSubjectType.TEACHER) return Optional.empty();
        return compensationRepository.findBySubjectTypeAndStaffIdAndEffectiveToIsNullOrderByIdAsc(PayrollSubjectType.TEACHER, self.id())
                .stream().filter(c -> c.getPayType() == PayrollPayType.PER_SESSION).findFirst();
    }

    private Earned earnedOf(StaffCompensation comp, Integer teacherId) {
        Integer node = comp.getPartnerId();
        LocalDateTime now = clock.now(node);
        LocalDate period = now.toLocalDate().withDayOfMonth(1);
        // Cùng định nghĩa "buổi được trả" với kỳ lương (payroll.sessionBasis + xác nhận thủ công của học vụ), để phần ứng trước
        // không vượt phần kỳ lương sẽ trả cho cùng các buổi đó.
        PayrollUnit unit = unitOf(node);
        long sessions = payrollSessionService.paidSessions(unit.rootId(), node, List.of(teacherId), unit.coveredNodeIds(),
                period, now.toLocalDate()).getOrDefault(teacherId, 0L);
        BigDecimal earned = comp.getBaseAmount().multiply(BigDecimal.valueOf(sessions));
        BigDecimal advanced = advanceRepository.sumAmount(node, teacherId, period, ADVANCE_COUNTED);
        boolean pending = advanceRepository.findByTeacherIdOrderByRequestedAtDesc(teacherId).stream()
                .anyMatch(a -> a.getPartnerId().equals(node) && a.getStatus() == PayrollAdvanceStatus.REQUESTED);
        return new Earned(period, sessions, earned, advanced, pending);
    }

    @Override
    @Transactional(readOnly = true)
    public MyAdvance myAdvance(User caller) {
        Subject self = resolveSelf(caller);
        Optional<StaffCompensation> contract = perSessionContract(self);
        List<AdvanceView> history = self.type() == PayrollSubjectType.TEACHER
                ? advanceRepository.findByTeacherIdOrderByRequestedAtDesc(self.id()).stream()
                        .map(a -> toAdvanceView(a, self.name())).toList()
                : List.of();
        if (contract.isEmpty()) {
            return new MyAdvance(false, null, BigDecimal.ZERO, null, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    false, history);
        }
        StaffCompensation comp = contract.get();
        Earned e = earnedOf(comp, self.id());
        return new MyAdvance(true, comp.getCurrency(), comp.getBaseAmount(), e.period(), e.sessions(), e.earned(), e.advanced(),
                e.available(), e.pending(), history);
    }

    @Override
    @Transactional
    public MyAdvance requestAdvance(User caller, BigDecimal amount) {
        Subject self = resolveSelf(caller);
        StaffCompensation comp = perSessionContract(self).orElseThrow(() -> new BusinessException("PAY_ADVANCE_NOT_ELIGIBLE",
                "Only teachers paid per session can request their pay early."));
        Earned e = earnedOf(comp, self.id());
        if (e.pending()) {
            throw new BusinessException("PAY_ADVANCE_PENDING", "You already have a request waiting for the center.");
        }
        BigDecimal requested = amount == null ? e.available() : amount;
        if (requested.signum() <= 0 || requested.compareTo(e.available()) > 0) {
            throw new BusinessException("PAY_ADVANCE_AMOUNT",
                    "You can request up to " + MONEY.format(e.available()) + " " + comp.getCurrency() + " for the sessions you have taught.");
        }
        try {
            advanceRepository.saveAndFlush(PayrollAdvance.builder()
                    .partnerId(comp.getPartnerId()).teacherId(self.id()).period(e.period())
                    .amount(requested).currency(comp.getCurrency()).ratePerSession(comp.getBaseAmount())
                    .status(PayrollAdvanceStatus.REQUESTED).requestedAt(LocalDateTime.now()).build());
        } catch (org.springframework.dao.DataIntegrityViolationException race) {
            // Hai lần bấm cùng lúc: chỉ mục duy nhất của yêu cầu đang chờ chặn lần thứ hai.
            throw new BusinessException("PAY_ADVANCE_PENDING", "You already have a request waiting for the center.");
        }
        audit(comp.getPartnerId(), null, null, "ADVANCE_REQUESTED", caller,
                self.name() + ": " + MONEY.format(requested) + " " + comp.getCurrency());
        // Báo chủ trung tâm và kế toán (người chuyển khoản): trước đây họ chỉ thấy khi tự mở trang Bảng lương.
        // notifyStaffRole luôn gửi cả chủ trường và tự nuốt lỗi, không làm hỏng yêu cầu đã lưu.
        partnerRepository.findById(comp.getPartnerId()).map(Partner::resolveTenantRootId).ifPresent(rootId ->
                notificationService.notifyStaffRole(rootId, StaffRole.ACCOUNTANT, StaffNotice.PAY_ADVANCE_REQUESTED,
                        self.name() + " — " + MONEY.format(requested) + " " + comp.getCurrency(), "/admin/payroll"));
        return myAdvance(caller);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdvanceView> listAdvances(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        List<PayrollAdvance> advances = advanceRepository.findByPartnerIdInOrderByRequestedAtDesc(
                unit.treeIds().stream().filter(unit::writes).toList());
        Map<Integer, String> names = teacherRepository.findAllById(advances.stream().map(PayrollAdvance::getTeacherId).distinct().toList())
                .stream().collect(Collectors.toMap(Teacher::getId, t -> t.getFullName() == null ? "" : t.getFullName()));
        return advances.stream().map(a -> toAdvanceView(a, names.get(a.getTeacherId()))).toList();
    }

    @Override
    @Transactional
    public AdvanceView decideAdvance(User caller, Integer advanceId, boolean paid, String note) {
        PayrollScope scope = requireManagerWithPlan(caller);
        PayrollAdvance advance = advanceRepository.findById(advanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Advance not found: " + advanceId));
        if (!scope.unit().writes(advance.getPartnerId())) {
            throw new ForbiddenException("This request belongs to another unit.");
        }
        if (advance.getStatus() != PayrollAdvanceStatus.REQUESTED) {
            throw new BusinessException("This request has already been handled.");
        }
        assertNotEditingSelfPayslip(scope.ctx(), PayrollSubjectType.TEACHER, advance.getTeacherId());
        advance.setStatus(paid ? PayrollAdvanceStatus.PAID : PayrollAdvanceStatus.REJECTED);
        advance.setNote(note == null || note.isBlank() ? null : note.trim());
        advance.setDecidedAt(LocalDateTime.now());
        advance.setDecidedBy(caller.getId());
        advanceRepository.save(advance);
        String name = teacherRepository.findById(advance.getTeacherId()).map(Teacher::getFullName).orElse("#" + advance.getTeacherId());
        audit(advance.getPartnerId(), null, null, paid ? "ADVANCE_PAID" : "ADVANCE_REJECTED", caller,
                name + ": " + MONEY.format(advance.getAmount()) + " " + advance.getCurrency());
        return toAdvanceView(advance, name);
    }

    private static AdvanceView toAdvanceView(PayrollAdvance a, String teacherName) {
        return new AdvanceView(a.getId(), a.getTeacherId(), teacherName, a.getPeriod(), a.getAmount(), a.getCurrency(),
                a.getStatus(), a.getNote(), a.getRequestedAt(), a.getDecidedAt(), a.getSettledPeriodId());
    }

    // ─────────────────────────── Quy tắc khấu trừ ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<DeductionRuleView> listDeductionRules(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        return ruleRepository.findByPartnerIdOrderByIdAsc(unit.nodeId()).stream().map(PayrollServiceImpl::toRuleView).toList();
    }

    @Override
    @Transactional
    public DeductionRuleView createDeductionRule(User caller, DeductionRuleRequest request) {
        PayrollUnit unit = requireManagerWithPlan(caller).unit();
        validateRule(request);
        PayrollDeductionRule saved = ruleRepository.save(PayrollDeductionRule.builder()
                .partnerId(unit.nodeId()).label(request.label().trim()).percent(request.percent())
                .capAmount(request.capAmount()).appliesTo(normalizeScope(request.appliesTo()))
                .isActive(request.active() == null || request.active()).createdBy(caller.getId()).build());
        audit(unit.nodeId(), null, null, "RULE_CREATED", caller, saved.getLabel() + " " + saved.getPercent() + "%");
        return toRuleView(saved);
    }

    @Override
    @Transactional
    public DeductionRuleView updateDeductionRule(User caller, Integer ruleId, DeductionRuleRequest request) {
        PayrollUnit unit = requireManagerWithPlan(caller).unit();
        validateRule(request);
        PayrollDeductionRule rule = ruleRepository.findByIdAndPartnerId(ruleId, unit.nodeId())
                .orElseThrow(() -> new ResourceNotFoundException("Deduction rule not found: " + ruleId));
        rule.setLabel(request.label().trim());
        rule.setPercent(request.percent());
        rule.setCapAmount(request.capAmount());
        rule.setAppliesTo(normalizeScope(request.appliesTo()));
        if (request.active() != null) rule.setIsActive(request.active());
        ruleRepository.save(rule);
        audit(unit.nodeId(), null, null, "RULE_UPDATED", caller, rule.getLabel() + " " + rule.getPercent() + "% active=" + rule.getIsActive());
        return toRuleView(rule);
    }

    @Override
    @Transactional
    public void deleteDeductionRule(User caller, Integer ruleId) {
        PayrollUnit unit = requireManagerWithPlan(caller).unit();
        PayrollDeductionRule rule = ruleRepository.findByIdAndPartnerId(ruleId, unit.nodeId())
                .orElseThrow(() -> new ResourceNotFoundException("Deduction rule not found: " + ruleId));
        // Dòng đã sinh ở kỳ DRAFT sẽ bị gỡ ở lần đồng bộ kế; kỳ đã khoá giữ nguyên (sổ cái).
        ruleRepository.delete(rule);
        audit(unit.nodeId(), null, null, "RULE_DELETED", caller, rule.getLabel());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeductionRuleSuggestion> suggestDeductionRules(User caller) {
        PayrollUnit unit = requireManager(caller).unit();
        String country = resolvePartnerCountry(unit.nodeId());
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
        PayrollPeriod period = findReadablePeriod(requireManager(caller), periodId);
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
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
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
        if (item.getItemType() == PayrollItemType.DEDUCTION && request.amount() != null) {
            assertNetNotNegative(period, item.getSubjectType(), item.getStaffId());
        }
        recomputeTotals(period);
        Subject subject = findSubjectInTree(item.getSubjectType(), item.getStaffId(), scope.unit().rootId());
        audit(period.getPartnerId(), period.getId(), item.getId(), "ITEM_UPDATED", caller,
                subject.name() + ": " + item.getItemType() + " " + MONEY.format(before) + " → " + MONEY.format(item.getAmount()));
        return toItemView(item, subject.name());
    }

    @Override
    @Transactional
    public PeriodDetail setWorkUnits(User caller, Integer periodId, SetWorkUnitsRequest request) {
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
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
        Subject subject = findSubjectInTree(type, request.staffId(), scope.unit().rootId());
        audit(period.getPartnerId(), periodId, base.getId(), "WORK_UNITS_UPDATED", caller,
                subject.name() + ": " + base.getPayType() + " " + units + " x " + base.getBaseAmount());
        return buildPeriodDetail(period, scope.unit());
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
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT) {
            throw new BusinessException("The payroll period is locked — bulk import is only allowed while it is a draft.");
        }
        ExcelImportSupport.validateXlsx(file, "File is empty.", "Only .xlsx files are accepted.");

        // Khớp tên: chuẩn hoá (bỏ dấu, thường hoá) để "Nguyễn Văn A" khớp "nguyen van a".
        // Trùng tên giữa nhân sự và giáo viên → dòng lỗi, bắt người dùng ghi rõ "(GV)".
        Map<String, List<Subject>> byName = new HashMap<>();
        for (Subject s : activeSubjects(scope.unit())) {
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
        PayrollScope scope = requireManager(caller);
        PayrollPeriod period = findReadablePeriod(scope, periodId);
        PeriodDetail detail = buildPeriodDetail(period, scope.unit());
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
        PayrollUnit unit = requireManager(caller).unit();
        LocalDate thisMonth = YearMonth.now().atDay(1);
        PeriodSummary current = periodRepository.findByPartnerIdAndPeriod(unit.nodeId(), thisMonth)
                .map(p -> toPeriodSummary(p, unit)).orElse(null);
        // Kỳ chi nhánh đã chốt, đang chờ trụ sở duyệt (P4.10) — chỉ root duyệt nên chỉ root đếm.
        List<Integer> branchIds = unit.treeIds().stream().filter(id -> !id.equals(unit.rootId())).toList();
        int pendingBranchApprovals = unit.isRoot() && !branchIds.isEmpty()
                ? (int) periodRepository.countByPartnerIdInAndStatus(branchIds, PayrollPeriodStatus.LOCKED)
                : 0;
        List<StaffCompensation> open = openContractsPaidBy(unit, subjectsByKey(unit.rootId()));
        Set<SubjectKey> contracted = new java.util.HashSet<>();
        open.forEach(c -> contracted.add(new SubjectKey(c.getSubjectType(), c.getStaffId())));
        int without = 0;
        for (Subject s : activeSubjects(unit)) {
            if (!contracted.contains(new SubjectKey(s.type(), s.id()))) without++;
        }
        return new PayrollOverview(current, pendingBranchApprovals, open.size(), without);
    }

    /**
     * Chủ chi nhánh xem được chi phí lương của chi nhánh mình kể cả khi trụ sở đang trả lương
     * thay — trước đây trang Bảng lương trả 403 và họ không biết người của mình tốn bao nhiêu.
     * Chỉ đọc số đã chốt (cùng nguồn với trục chi phí lương của Ma trận, theo node của dòng
     * lương); sửa / chốt / chi vẫn là việc của đơn vị trả lương (P4.10).
     */
    @Override
    @Transactional(readOnly = true)
    public com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollCost branchCost(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        boolean branchManager = !ctx.isRootNode()
                && (ctx.isBranchOwner() || (ctx.isStaff() && ctx.role() == StaffRole.ACCOUNTANT));
        if (!branchManager) {
            throw new ForbiddenException("Only a branch owner or branch accountant can view branch payroll cost.");
        }
        Integer branchId = ctx.partnerId();
        PayrollUnit unit = unitOf(branchId);
        YearMonth now = YearMonth.now();
        LocalDate from = now.minusMonths(5).atDay(1);
        LocalDate to = now.atDay(1);
        Map<LocalDate, BigDecimal> byMonth = new java.util.HashMap<>();
        itemRepository.staffCostTrend(unit.rootId(), List.of(branchId), from, to)
                .forEach(row -> byMonth.put(row.getBucket(), row.getValue()));
        List<com.moovpark.moovparkbackend.dto.response.PayrollResponses.MonthCost> months = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            LocalDate month = now.minusMonths(i).atDay(1);
            months.add(new com.moovpark.moovparkbackend.dto.response.PayrollResponses.MonthCost(
                    month, byMonth.getOrDefault(month, BigDecimal.ZERO)));
        }
        return new com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollCost(
                CurrencyResolver.fromCountry(resolvePartnerCountry(branchId)),
                !unit.selfPaidBranchIds().contains(branchId), months);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodDetail periodDetail(User caller, Integer periodId) {
        return periodDetail(caller, periodId, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PeriodDetail periodDetail(User caller, Integer periodId, Integer branchId) {
        PayrollScope scope = requireManager(caller);
        if (branchId != null && !scope.ctx().visiblePartnerIds().contains(branchId)) {
            throw new ForbiddenException("Payroll branch is outside your visible scope.");
        }
        PayrollPeriod period = findReadablePeriod(scope, periodId);
        return buildPeriodDetail(period, scope.unit(), List.of(), branchId);
    }

    @Override
    @Transactional
    public ItemView addItem(User caller, Integer periodId, AddItemRequest request) {
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
        if (period.getStatus() != PayrollPeriodStatus.DRAFT && request.itemType() != PayrollItemType.ADJUSTMENT) {
            throw new BusinessException("The payroll period is locked — only ADJUSTMENT lines can be added.");
        }
        if (request.itemType() == PayrollItemType.BASE) {
            throw new BusinessException("BASE lines are generated automatically when the period is created and cannot be added manually.");
        }
        assertNotEditingSelfPayslip(ctx, request.subjectType(), request.staffId());
        // Người đơn vị đang trả, hoặc người đã có dòng trong kỳ — kỳ cũ của trụ sở vẫn phải
        // điều chỉnh được cho nhân viên chi nhánh dù sau đó chi nhánh bật tự chạy lương.
        PayrollSubjectType subjectType = subjectTypeOrStaff(request.subjectType());
        Subject subject = findSubjectInTree(subjectType, request.staffId(), scope.unit().rootId());
        boolean alreadyInPeriod = !itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(
                period.getId(), subjectType, subject.id()).isEmpty();
        if (!alreadyInPeriod && !pays(scope.unit(), subject)) {
            throw new ResourceNotFoundException(
                    (subjectType == PayrollSubjectType.TEACHER ? "Teacher" : "Staff") + " not found: " + request.staffId());
        }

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

        if (saved.getItemType() == PayrollItemType.DEDUCTION) {
            assertNetNotNegative(period, saved.getSubjectType(), saved.getStaffId());
        }
        recomputeTotals(period);
        audit(period.getPartnerId(), period.getId(), saved.getId(), "ITEM_ADDED", caller,
                subject.name() + ": " + saved.getItemType() + " " + MONEY.format(saved.getAmount()) + (saved.getLabel() != null ? " (" + saved.getLabel() + ")" : ""));
        return toItemView(saved, subject.name());
    }

    @Override
    @Transactional
    public void removeItem(User caller, Integer periodId, Integer itemId) {
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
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
        PayrollScope scope = requireManagerWithPlan(caller);
        PayrollPeriod period = findWritablePeriod(scope, periodId);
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
        // P4.10: kỳ của chi nhánh cũng do trụ sở duyệt → luôn nhắc chủ ROOT.
        Integer rootId = scope.unit().rootId();
        partnerRepository.findById(rootId).map(Partner::getUserId)
                .filter(uid -> !uid.equals(caller.getId()))
                .ifPresent(uid -> notificationService.notifyStaffUser(rootId, uid,
                        StaffNotice.PAYROLL_LOCKED, periodLabel(period), "/admin/payroll"));
        return buildPeriodDetail(period, scope.unit());
    }

    @Override
    @Transactional
    public PeriodDetail approvePeriod(User caller, Integer periodId) {
        // Chủ trường HOẶC kế toán root — user chốt 2026-09-11: kế toán được duyệt + xác nhận chi.
        // P4.10 ("cách 2"): chi nhánh chốt → TRỤ SỞ duyệt → chi nhánh chi. Chi nhánh không tự
        //   duyệt kỳ của mình: tiền chi nhánh trực thuộc nằm ở tài khoản của trụ sở.
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        if (!scope.unit().isRoot()) {
            throw new ForbiddenException("Payroll periods are approved by the headquarters.");
        }
        PayrollPeriod period = findReadablePeriod(scope, periodId);
        if (period.getStatus() != PayrollPeriodStatus.LOCKED) {
            throw new BusinessException("Only locked (LOCKED) periods can be approved.");
        }
        assertPeriodHasNoSelfPayslip(ctx, period);
        assertCreatorMayApprove(scope, period, caller);
        period.setStatus(PayrollPeriodStatus.APPROVED);
        period.setApprovedAt(java.time.LocalDateTime.now());
        period.setApprovedBy(caller.getId());
        periodRepository.save(period);
        audit(period.getPartnerId(), period.getId(), null, "APPROVED", caller, periodLabel(period));
        // Kế toán chuyển tiền — báo họ biết đã được phép chi. Kỳ của chi nhánh: báo kế toán +
        // chủ CHI NHÁNH (notifyStaffRole lấy người theo node được truyền vào).
        notificationService.notifyStaffRole(period.getPartnerId(), StaffRole.ACCOUNTANT,
                StaffNotice.PAYROLL_APPROVED, periodLabel(period), "/admin/payroll");
        return buildPeriodDetail(period, scope.unit());
    }

    @Override
    @Transactional
    public PeriodDetail markPaid(User caller, Integer periodId) {
        PayrollScope scope = requireManagerWithPlan(caller);
        CallerContext ctx = scope.ctx();
        PayrollPeriod period = findWritablePeriod(scope, periodId);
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
        // Dòng lương cả kỳ đã nạp sẵn → thực nhận tính từ đó (trước: 1 câu lại cho MỖI người).
        Map<SubjectKey, List<PayrollItem>> itemsBySubject = new java.util.LinkedHashMap<>();
        for (PayrollItem item : itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId())) {
            itemsBySubject.computeIfAbsent(new SubjectKey(item.getSubjectType(), item.getStaffId()),
                    k -> new ArrayList<>()).add(item);
        }
        for (var entry : itemsBySubject.entrySet()) {
            SubjectKey key = entry.getKey();
            if (alreadyPaid.contains(key)) continue;
            BigDecimal net = netOf(entry.getValue());
            payoutRepository.save(PayrollPayout.builder()
                    .periodId(period.getId()).partnerId(period.getPartnerId())
                    .subjectType(key.type()).staffId(key.id())
                    .amount(net).currency(period.getCurrency())
                    .paidAt(LocalDateTime.now()).paidBy(caller.getId()).build());
            notifyOnePayslipReady(period, key.type(), key.id(), lang);
        }
        audit(period.getPartnerId(), period.getId(), null, "PAID", caller, periodLabel(period));
        return buildPeriodDetail(period, scope.unit());
    }

    private BigDecimal netOf(PayrollPeriod period, SubjectKey key) {
        return netOf(itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(period.getId(), key.type(), key.id()));
    }

    /** Thực nhận = khoản cộng − |khấu trừ| (BigDecimal cộng chính xác nên thứ tự dòng không ảnh hưởng). */
    private static BigDecimal netOf(List<PayrollItem> items) {
        BigDecimal net = BigDecimal.ZERO;
        for (PayrollItem i : items) {
            net = i.getItemType() == PayrollItemType.DEDUCTION ? net.subtract(i.getAmount().abs()) : net.add(i.getAmount());
        }
        return net;
    }

    private String resolveLang(Integer partnerId) {
        // Chi nhánh thường không tự khai ngôn ngữ → theo root.
        return partnerRepository.findById(partnerId)
                .map(Partner::getSourceLang).filter(l -> l != null && !l.isBlank())
                .or(() -> partnerRepository.findById(rootOf(partnerId))
                        .map(Partner::getSourceLang).filter(l -> l != null && !l.isBlank()))
                .orElse("en");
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
        // Người từng làm ở trung tâm khác vẫn còn dòng lương cũ mang id đó; chỉ trả
        // về kỳ của cây tenant mà họ đang thuộc. Kiểm 1 lần cho mỗi đơn vị (trước: mỗi kỳ 1 lần).
        Map<Integer, Boolean> inTree = new HashMap<>();
        List<PayrollPeriod> periods = itemRepository.findVisiblePeriodsForSubject(self.type(), self.id(), SELF_VISIBLE_STATUSES)
                .stream()
                .filter(period -> inTree.computeIfAbsent(period.getPartnerId(), pid -> belongsToTree(self, pid)))
                .toList();
        if (periods.isEmpty()) return List.of();
        // Dòng lương của mọi kỳ: 1 câu (trước: dựng cả phiếu lương — 1 câu dòng lương + partner — cho MỖI kỳ
        // chỉ để lấy số thực nhận). Cùng công thức với buildPayslip: tổng khoản cộng − |khấu trừ|.
        Map<Integer, List<PayrollItem>> itemsByPeriod = itemRepository
                .findByPeriodIdInAndSubjectTypeAndStaffIdOrderByPeriodIdAscItemTypeAsc(
                        periods.stream().map(PayrollPeriod::getId).toList(), self.type(), self.id())
                .stream().collect(Collectors.groupingBy(PayrollItem::getPeriodId));
        return periods.stream()
                .map(period -> new MyPeriod(period.getId(), period.getPeriod(), period.getStatus(),
                        period.getCurrency(), netOf(itemsByPeriod.getOrDefault(period.getId(), List.of()))))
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
        if (!belongsToTree(self, period.getPartnerId())) {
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
        PayrollScope scope = requireManager(caller);
        PayrollPeriod period = findReadablePeriod(scope, periodId);
        Subject subject = findSubjectInTree(subjectTypeOrStaff(subjectType), staffId, scope.unit().rootId());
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

    /**
     * Đơn vị trả lương (P4.10, docs/ROLE_FUNCTION_MAP.md §11.13): root, hoặc chi nhánh được
     * bật "Tự chạy bảng lương" ({@link DelegatedCapability#PREPARE_BRANCH_PAYROLL}). Luật:
     * hợp đồng lương gắn với đơn vị ký, đơn vị đó trả.
     *
     * @param treeIds              root + mọi chi nhánh
     * @param selfPaidBranchIds    chi nhánh đang tự chạy lương — trụ sở KHÔNG trả nhân viên,
     *                             buổi dạy, hoa hồng phát sinh ở các chi nhánh này
     * @param partnerOnlyTeacherIds (chỉ ở root) giáo viên của ĐỐI TÁC: chỉ được phân công ở đơn vị
     *                             do công ty khác vận hành và chưa có hợp đồng với root (P4.3)
     */
    private record PayrollUnit(Integer nodeId, Integer rootId, List<Integer> treeIds, Set<Integer> selfPaidBranchIds,
                               Set<Integer> partnerOnlyTeacherIds) {

        /** Đơn vị có trả lương cho giáo viên {@code teacherId} không — xem {@code pays}. */
        boolean paysTeacher(Integer teacherId, Set<Integer> branchTeacherIds) {
            return isRoot() ? !partnerOnlyTeacherIds.contains(teacherId) : branchTeacherIds.contains(teacherId);
        }

        boolean isRoot() {
            return nodeId.equals(rootId);
        }

        /** Nhân viên gắn node {@code staffNodeId} có do đơn vị này trả lương không. */
        boolean paysStaffAt(Integer staffNodeId) {
            return isRoot() ? !selfPaidBranchIds.contains(staffNodeId) : nodeId.equals(staffNodeId);
        }

        /** Node có buổi dạy / khoản thu mà kỳ của đơn vị này trả. */
        List<Integer> coveredNodeIds() {
            return isRoot()
                    ? treeIds.stream().filter(id -> !selfPaidBranchIds.contains(id)).toList()
                    : List.of(nodeId);
        }

        /**
         * Đơn vị ký hợp đồng được đọc: nhân viên thuộc đúng một node nên hợp đồng đi theo
         * NGƯỜI (cả cây — chi nhánh vừa bật tự chạy lương dùng luôn hợp đồng trụ sở đã ký,
         * không phải ký lại); giáo viên dạy nhiều nơi có một hợp đồng với mỗi đơn vị.
         */
        List<Integer> contractUnitsFor(PayrollSubjectType type) {
            return type == PayrollSubjectType.TEACHER ? List.of(nodeId) : treeIds;
        }

        /**
         * Đơn vị này được GHI (sửa dòng, chốt, chi) kỳ của node {@code periodNodeId} không: kỳ của
         * chính nó; root ghi thêm được kỳ của chi nhánh đã TẮT tự chạy lương — không thì kỳ dở dang
         * đó kẹt, không còn ai chốt/chi được. Một nguồn cho cả chốt chặn ({@code findWritablePeriod})
         * lẫn cờ {@code writable} FE đọc — hai nơi tự suy riêng là hai nơi lệch nhau.
         */
        boolean writes(Integer periodNodeId) {
            if (nodeId.equals(periodNodeId)) return true;
            return isRoot() && treeIds.contains(periodNodeId) && !selfPaidBranchIds.contains(periodNodeId);
        }
    }

    /** Người gọi + đơn vị họ quản lương. */
    private record PayrollScope(CallerContext ctx, PayrollUnit unit) {}

    private PayrollUnit unitOf(Integer nodeId) {
        Integer rootId = rootOf(nodeId);
        List<Integer> treeIds = new ArrayList<>();
        treeIds.add(rootId);
        Set<Integer> selfPaid = new java.util.HashSet<>();
        Set<Integer> thirdParty = new java.util.HashSet<>();
        for (Partner branch : partnerRepository.findByParentId(rootId)) {
            treeIds.add(branch.getId());
            if (delegationGuard.isDelegated(branch, DelegatedCapability.PREPARE_BRANCH_PAYROLL)) {
                selfPaid.add(branch.getId());
            }
            if (branch.getOperatedBy() == OperatedBy.THIRD_PARTY) {
                thirdParty.add(branch.getId());
            }
        }
        Set<Integer> partnerOnly = nodeId.equals(rootId) ? partnerOnlyTeachers(rootId, treeIds, thirdParty) : Set.of();
        return new PayrollUnit(nodeId, rootId, List.copyOf(treeIds), Set.copyOf(selfPaid), partnerOnly);
    }

    /**
     * P4.3 (§11.3 luật 3, §11.11): root không trả lương cho giáo viên của ĐỐI TÁC — người chỉ
     * được phân công ở đơn vị do công ty khác vận hành. Giáo viên pool vẫn thuộc root (L6) nên
     * phải suy từ phân công. Người đã có hợp đồng mở với root thì giữ nguyên: root đã ký thì
     * root trả, không âm thầm rơi khỏi kỳ lương.
     */
    private Set<Integer> partnerOnlyTeachers(Integer rootId, List<Integer> treeIds, Set<Integer> thirdParty) {
        if (thirdParty.isEmpty()) {
            return Set.of();
        }
        Map<Integer, Set<Integer>> zonesByTeacher = new HashMap<>();
        teacherZoneAssignmentRepository.findByZoneIdInAndStatus(treeIds, AssignmentStatus.ACTIVE)
                .forEach(a -> zonesByTeacher.computeIfAbsent(a.getTeacherId(), k -> new java.util.HashSet<>())
                        .add(a.getZoneId()));
        Set<Integer> contractedWithRoot = new java.util.HashSet<>();
        compensationRepository.findByPartnerIdOrderByEffectiveFromDesc(rootId).stream()
                .filter(c -> c.getSubjectType() == PayrollSubjectType.TEACHER && c.getEffectiveTo() == null)
                .forEach(c -> contractedWithRoot.add(c.getStaffId()));
        Set<Integer> out = new java.util.HashSet<>();
        zonesByTeacher.forEach((teacherId, zones) -> {
            if (thirdParty.containsAll(zones) && !contractedWithRoot.contains(teacherId)) {
                out.add(teacherId);
            }
        });
        return Set.copyOf(out);
    }

    /** Root của node (cây chỉ 2 tầng). */
    private Integer rootOf(Integer nodeId) {
        return partnerRepository.findById(nodeId)
                .map(p -> p.getParentId() == null ? p.getId() : p.getParentId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + nodeId));
    }

    /**
     * Người quản lương của một đơn vị: chủ hoặc kế toán root → đơn vị root; chủ hoặc kế toán
     * chi nhánh → đơn vị chi nhánh, chỉ khi trụ sở bật "Tự chạy bảng lương". Tắt công tắc thì
     * trụ sở trả lương chi nhánh đó như trước P4.10.
     */
    private PayrollScope requireManager(User caller) {
        CallerContext ctx = callerContextService.resolve(caller);
        if (ctx.isRootOwner() || (ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT)) {
            return new PayrollScope(ctx, unitOf(ctx.rootId()));
        }
        if (ctx.isBranchOwner() || (ctx.isStaff() && !ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT)) {
            PayrollUnit unit = unitOf(ctx.partnerId());
            if (!unit.selfPaidBranchIds().contains(ctx.partnerId())) {
                throw new ForbiddenException("Payroll for this branch is run by the headquarters.");
            }
            return new PayrollScope(ctx, unit);
        }
        throw new ForbiddenException("Only the school owner or accountant can manage payroll.");
    }

    /**
     * Quản lý + gói phải có PAYROLL. Chỉ gọi ở thao tác GHI: tenant Trial vẫn đọc/xuất
     * được bảng đã tạo, nhưng không tạo kỳ mới / ký lương / sửa dòng cho tới khi nâng gói.
     */
    private PayrollScope requireManagerWithPlan(User caller) {
        PayrollScope scope = requireManager(caller);
        quotaValidator.assertFeatureAllowed(
                com.moovpark.moovparkbackend.services.quota.PlanFeature.PAYROLL, scope.unit().rootId());
        return scope;
    }

    private PayrollPeriod loadPeriod(Integer periodId) {
        return periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found: " + periodId));
    }

    /** Kỳ đơn vị được XEM: kỳ của chính nó; root xem thêm kỳ của mọi chi nhánh (để duyệt). */
    private PayrollPeriod findReadablePeriod(PayrollScope scope, Integer periodId) {
        PayrollPeriod period = loadPeriod(periodId);
        PayrollUnit unit = scope.unit();
        boolean readable = period.getPartnerId().equals(unit.nodeId())
                || (unit.isRoot() && unit.treeIds().contains(period.getPartnerId()));
        if (!readable) {
            throw new ForbiddenException("The payroll period does not belong to your tenant.");
        }
        return period;
    }

    /** Kỳ đơn vị được GHI (sửa dòng, chốt, chi) — luật ở {@link PayrollUnit#writes}. */
    private PayrollPeriod findWritablePeriod(PayrollScope scope, Integer periodId) {
        PayrollPeriod period = loadPeriod(periodId);
        PayrollUnit unit = scope.unit();
        if (unit.writes(period.getPartnerId())) return period;
        boolean childOfRoot = unit.isRoot() && unit.treeIds().contains(period.getPartnerId());
        throw new ForbiddenException(childOfRoot
                ? "This payroll period is run by the branch — the headquarters can only view and approve it."
                : "The payroll period does not belong to your tenant.");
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
    /**
     * Khoản khấu trừ nhập tay không được làm thực nhận của một người âm (TC-E-16: lương 6.000.000 trừ 7.000.000 ra
     * -1.000.000 trên phiếu lương). Gọi SAU khi lưu dòng, trong cùng transaction: lỗi thì cả dòng bị rollback.
     */
    private void assertNetNotNegative(PayrollPeriod period, PayrollSubjectType subjectType, Integer staffId) {
        BigDecimal net = netOf(itemRepository.findByPeriodIdAndSubjectTypeAndStaffIdOrderByItemTypeAsc(
                period.getId(), subjectType, staffId));
        if (net.signum() < 0) {
            throw new BusinessException("PAYROLL_NET_NEGATIVE", "This deduction would make the net pay negative ("
                    + MONEY.format(net) + "). Lower the deduction or add the missing earnings first.");
        }
    }

    /**
     * Người tạo kỳ lương không tự duyệt kỳ do mình tạo khi còn người khác có quyền duyệt. Người duyệt hợp lệ là chủ
     * trung tâm hoặc kế toán root: kế toán tạo kỳ thì chủ luôn là người khác; chủ tạo kỳ thì phải còn một kế toán đang
     * hoạt động, nếu không (trung tâm nhỏ chỉ có chủ) chủ vẫn tự duyệt được. Kỳ cũ không có người tạo thì bỏ qua.
     */
    private void assertCreatorMayApprove(PayrollScope scope, PayrollPeriod period, User caller) {
        if (period.getCreatedBy() == null || !period.getCreatedBy().equals(caller.getId())) return;
        boolean anotherApprover = !scope.ctx().isOwner()
                || staffRepository.findActiveWithUserByPartnerId(scope.unit().rootId()).stream()
                        .anyMatch(s -> s.getRole() == StaffRole.ACCOUNTANT && !caller.getId().equals(s.getUserId()));
        if (anotherApprover) {
            throw new ForbiddenException("You created this payroll period, so another authorised person must approve it.");
        }
    }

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

    /** {@code viewer} = đơn vị của người gọi — quyết định cờ {@code writable} trong phần tóm tắt. */
    private PeriodDetail buildPeriodDetail(PayrollPeriod period, PayrollUnit viewer) {
        return buildPeriodDetail(period, viewer, List.of(), null);
    }

    private PeriodDetail buildPeriodDetail(PayrollPeriod period, PayrollUnit viewer, List<String> warnings,
                                           Integer branchId) {
        List<PayrollItem> allItems = itemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId());
        List<PayrollItem> items = branchId == null ? allItems
                : allItems.stream().filter(item -> branchId.equals(item.getPartnerId())).toList();
        Map<Integer, String> branchNames = partnerRepository.findAllById(
                        items.stream().map(PayrollItem::getPartnerId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        Map<SubjectKey, Subject> subjectByKey = subjectsByKey(rootOf(period.getPartnerId()));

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

        PeriodSummary summary = branchId == null ? toPeriodSummary(period, viewer) : filteredSummary(period, viewer, rows);
        return new PeriodDetail(summary, rows, warnings);
    }

    private PeriodSummary filteredSummary(PayrollPeriod period, PayrollUnit viewer, List<StaffRow> rows) {
        BigDecimal gross = rows.stream().map(r -> r.base().add(r.allowance()).add(r.commission())
                .add(r.bonus()).add(r.adjustment())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal deduction = rows.stream().map(StaffRow::deduction).reduce(BigDecimal.ZERO, BigDecimal::add);
        PeriodSummary source = toPeriodSummary(period, viewer);
        return new PeriodSummary(source.id(), source.period(), source.status(), source.currency(), gross, deduction,
                gross.subtract(deduction), rows.size(), source.lockedAt(), source.lockedByName(),
                source.approvedAt(), source.approvedByName(), source.paidAt(), source.paidByName(),
                source.partnerId(), source.partnerName(), source.writable());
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

        // Đầu phiếu = đơn vị trả lương (P4.10: có thể là chi nhánh); chi nhánh chưa khai địa
        // chỉ/điện thoại/logo thì lấy của root.
        Partner center = partnerRepository.findById(period.getPartnerId()).orElse(null);
        Partner root = center == null || center.getParentId() == null ? center
                : partnerRepository.findById(center.getParentId()).orElse(center);
        return new Payslip(
                subject.name(), subject.position(), period.getPeriod(), period.getCurrency(),
                views, gross.subtract(deduction),
                center != null ? center.getName() : null,
                firstFilled(center, root, Partner::getAddress),
                firstFilled(center, root, Partner::getPhone),
                firstFilled(center, root, Partner::getAvatarUrl),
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

    /** Quốc gia (→ tiền tệ) của đơn vị; chi nhánh chưa khai thì theo root. */
    private String resolvePartnerCountry(Integer partnerId) {
        Partner node = partnerRepository.findById(partnerId).orElse(null);
        if (node == null) return null;
        if (isFilled(node.getCountry()) || node.getParentId() == null) return node.getCountry();
        return partnerRepository.findById(node.getParentId()).map(Partner::getCountry).orElse(null);
    }

    private static String firstFilled(Partner node, Partner fallback, java.util.function.Function<Partner, String> field) {
        if (node != null && isFilled(field.apply(node))) return field.apply(node);
        return fallback != null ? field.apply(fallback) : null;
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

    private PeriodSummary toPeriodSummary(PayrollPeriod p, PayrollUnit viewer) {
        return new PeriodSummary(p.getId(), p.getPeriod(), p.getStatus(), p.getCurrency(),
                p.getTotalGross(), p.getTotalDeduction(), p.getTotalNet(), p.getStaffCount(),
                p.getLockedAt(), userName(p.getLockedBy()),
                p.getApprovedAt(), userName(p.getApprovedBy()),
                p.getPaidAt(), userName(p.getPaidBy()),
                p.getPartnerId(), partnerRepository.findById(p.getPartnerId()).map(Partner::getName).orElse(null),
                viewer.writes(p.getPartnerId()));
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
