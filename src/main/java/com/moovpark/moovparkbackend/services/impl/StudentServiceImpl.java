package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class StudentServiceImpl implements StudentService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final com.moovpark.moovparkbackend.services.EnrollmentService enrollmentService;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;
    private final PlanQuotaValidator quotaValidator;
    private final DelegationGuard delegationGuard;
    private final com.moovpark.moovparkbackend.services.ParentProvisioningService parentProvisioningService;
    private final com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;
    private final com.moovpark.moovparkbackend.services.WinbackService winbackService;
    private final com.moovpark.moovparkbackend.repositories.TuitionChargeRepository tuitionChargeRepository;

    /** Chủ tài khoản zone cần uỷ quyền; staff vận hành tại zone dùng quyền theo role. */
    private void assertStudentDelegation(ScopeInfo scope, StudentAccessContext context) {
        if (scope.isZone() && context.requiresBranchDelegation()) {
            delegationGuard.assertDelegated(scope.zoneId(), DelegatedCapability.MANAGE_STUDENTS);
        }
    }

    /**
     * Resolve scope cua partner caller:
     * - Zone (PartnerType=PARTNER + co parent) → tra ve parent.id (= rootTenantId)
     *   va flag isZone = true.
     * - Root (Complex/Center) → tra ve chinh id, flag isZone = false.
     *
     * WHY tap trung 1 cho?
     *   -> Cac method pageStudents/listStudents/createStudent deu can biet:
     *      a) Caller la zone hay root? (chon query scope)
     *      b) Neu zone -> zoneId nguyen ban (cho findEnrolledInZone)
     *      c) rootTenantId thuc su (cho create + count pool)
     *   -> Goi 1 helper tranh duplicate logic + sync bug.
     */
    private record ScopeInfo(Integer rootTenantId, Integer zoneId, boolean isZone) {}

    private ScopeInfo resolveScope(Integer partnerIdFromJwt) {
        var partner = partnerRepository.findById(partnerIdFromJwt)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerIdFromJwt));
        if (partner.getParentId() != null) {
            // PARTNER role caller = zone leaf. RootTenant = parent (Complex/Center).
            return new ScopeInfo(partner.getParentId(), partner.getId(), true);
        }
        // CENTER/COMPLEX caller = root tenant. zoneId KHONG co nghia o cap nay.
        return new ScopeInfo(partner.getId(), null, false);
    }

    // ──────────────────── List ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<StudentResponse.ParentSummary> listParents(StudentAccessContext context) {
        return parentRepository.findByPartnerId(context.partnerId())
                .stream()
                .map(p -> new StudentResponse.ParentSummary(
                        p.getId(),
                        p.getFullName(),
                        p.getPhone(),
                        p.getEmail()
                ))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentResponse.ParentSummary> searchParents(StudentAccessContext context, String search, int limit) {
        String normalized = (search == null) ? "" : search.trim();
        int safeLimit = Math.min(Math.max(limit, 1), 50); // chan abuse: cap 50 ket qua.
        var phoneTerms = phoneBlindIndex.searchTerms(normalized);
        return parentRepository
                .searchByPartnerId(context.partnerId(), normalized, phoneTerms.phoneHash(), phoneTerms.phoneTail(),
                        com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHash(normalized),
                        org.springframework.data.domain.PageRequest.of(0, safeLimit))
                .stream()
                .map(p -> new StudentResponse.ParentSummary(p.getId(), p.getFullName(), p.getPhone(), p.getEmail()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentResponse.StudentSummary> listStudents(StudentAccessContext context) {
        var scope = resolveScope(context.partnerId());
        assertStudentDelegation(scope, context);
        // Zone view: HS "nhà" (branch_id=zone) + "khách" (enrolled lớp zone).
        // Root view: toan pool theo rootTenantId.
        var students = scope.isZone()
                ? studentRepository.findInZoneScope(scope.zoneId())
                : studentRepository.findWithDetailsByRootTenantId(scope.rootTenantId());
        // WHY LinkedHashSet: dedupe o app layer sau JOIN FETCH (Hibernate cartesian
        // co the tao duplicate row khi fetch nhieu OneToMany cung luc).
        Set<Integer> partnerRun = partnerRunNodeIds(scope);
        return new java.util.LinkedHashSet<>(students)
                .stream()
                .map(s -> toSummary(s, scope, partnerRun))
                .toList();
    }

    /**
     * Paginated student list — 2-query pattern.
     *
     * WHY 2 query thay vi 1 paginated JOIN FETCH?
     *   → JPA Pageable + collection JOIN FETCH gay warning HHH000104:
     *     "applying in memory!" — Hibernate load TOAN BO row roi paginate JS-side.
     *     2-query: query 1 lay ID page (no fetch, fast index scan + count),
     *     query 2 fetch detail cho ID set bounded → no multiplication.
     *
     * WHY merge order tu page 1 (orderedIds) thay vi tu query 2?
     *   → Query 2 dung "WHERE id IN (...)" — JPA khong guarantee row order khop
     *     thu tu IN. Phai map theo Map<Id, Student> roi reorder theo page 1's IDs.
     *
     * @param search empty/null → khong filter. Trim space + lowercase tai DB.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<StudentResponse.StudentSummary> pageStudents(
            StudentAccessContext context, String search, Integer branchId, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();

        // Dual-mode: zone caller (PARTNER) -> scope theo enrollment;
        //            root caller (CENTER/COMPLEX) -> scope theo rootTenantId.
        var scope = resolveScope(context.partnerId());
        assertStudentDelegation(scope, context);
        // Zone: HS nhà + khách (pageStudentIdsInZoneScope). Root: toan pool.
        var phoneTerms = phoneBlindIndex.searchTerms(normalizedSearch);
        Page<Integer> idPage = scope.isZone()
                ? studentRepository.pageStudentIdsInZoneScope(scope.zoneId(), normalizedSearch,
                        phoneTerms.phoneHash(), phoneTerms.phoneTail(), pageable)
                : studentRepository.pageStudentIds(scope.rootTenantId(), normalizedSearch,
                        branchId, phoneTerms.phoneHash(), phoneTerms.phoneTail(), pageable);
        if (idPage.isEmpty()) {
            return new PageImpl<>(java.util.List.of(), pageable, idPage.getTotalElements());
        }

        List<Integer> orderedIds = idPage.getContent();
        List<Student> students = studentRepository.findWithDetailsByIdIn(orderedIds);

        // Reorder per page 1's IDs (preserve sort + handle JOIN FETCH duplicates).
        Map<Integer, Student> byId = students.stream()
                .collect(Collectors.toMap(Student::getId, s -> s, (a, b) -> a));

        Set<Integer> partnerRun = partnerRunNodeIds(scope);
        List<StudentResponse.StudentSummary> summaries = orderedIds.stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(s -> toSummary(s, scope, partnerRun))
                .toList();

        return new PageImpl<>(summaries, pageable, idPage.getTotalElements());
    }

    // ──────────────────── Detail ────────────────────

    @Override
    @Transactional(readOnly = true)
    public StudentResponse.StudentDetail getStudent(Integer studentId, StudentAccessContext context) {
        var student = findReadableStudent(studentId, context.partnerId());
        var descriptions = parseDescriptions(student.getDescriptionJson());

        return new StudentResponse.StudentDetail(
                student.getId(),
                student.getFullName(),
                student.getGender() != null ? student.getGender().name() : null,
                student.getDateOfBirth(),
                student.getStatus(),
                student.getParentId(),
                student.getParent() != null ? student.getParent().getFullName() : null,
                student.getParent() != null ? student.getParent().getPhone() : null,
                student.getParent() != null ? student.getParent().getEmail() : null,
                student.getParent() != null ? student.getParent().getAddress() : null,
                student.getStudentClasses().stream().map(StudentClass::getClassId).toList(),
                student.getBranchId(),
                descriptions,
                student.getParent() != null ? student.getParent().isMarketingConsent() : null
        );
    }

    // ──────────────────── Create (dual-mode) ────────────────────

    /**
     * WHY: Dual-mode — parentId != null means link to existing parent,
     * parentId == null means create new User + Parent.
     * Flows are clearly separated so intent is obvious.
     */
    @Override
    @Transactional
    public Integer createStudent(StudentCreateRequest request, StudentAccessContext context) {
        Integer partnerId = context.partnerId();
        var scope = resolveScope(partnerId);
        assertStudentDelegation(scope, context);
        // Quota gate (plan_limits): tran HS chi dem status "Currently studying".
        // -> Chi chan khi HS moi VAO trang thai do; tao HS alumni/nghi (status khac)
        //    khong an quota nen khong block du da day tran.
        String newStatus = request.status() != null ? request.status() : StudentStatus.CURRENTLY_STUDYING;
        if (StudentStatus.CURRENTLY_STUDYING.equals(newStatus)) {
            quotaValidator.assertCanAdd(QuotaResource.STUDENT, partnerId);
        }
        // WHY resolveScope khi tao moi?
        //   -> PARTNER (zone) tao HS thi rootTenantId phai la PARENT cua zone
        //      (= Complex/Center), KHONG phai zone id. Student luon vao pool root.
        int parentId = resolveParent(request, scope.rootTenantId());
        assertNotDuplicate(parentId, request);
        assertNotDuplicateByPhone(request, scope.rootTenantId());
        // Đồng ý nhận ưu đãi ghi nhận tại quầy: chỉ "có" mới ghi, không bao giờ rút lại lựa chọn phụ huynh đã bật trong app.
        if (Boolean.TRUE.equals(request.marketingConsent())) {
            winbackService.setConsent(parentId, true, "STAFF");
        }
        // Center nhà (P5): zone tạo -> nhà = chính zone; root tạo -> theo selector
        //   (validate là chi nhánh con của root), bỏ trống -> null (HS cấp chuỗi).
        Integer branchId = resolveHomeBranch(scope, request.branchId());
        if (branchId == null && !scope.isZone()) {
            branchId = requireCenterHomeBranch(scope.rootTenantId());
        }
        var student = buildStudent(request, scope.rootTenantId(), parentId, branchId);
        studentRepository.save(student);
        log.info("Student created: name={}, rootTenantId={}, branchId={}",
                request.fullName(), scope.rootTenantId(), branchId);
        return student.getId();
    }

    /**
     * TC-C-01: cùng phụ huynh + cùng họ tên (không phân biệt hoa thường/khoảng trắng) + cùng ngày sinh = nghi trùng hồ sơ.
     * Cần ngày sinh để so — thiếu ngày sinh thì không đủ căn cứ nên không chặn. Gửi lại với {@code confirmDuplicate=true}
     * để tạo có chủ đích (anh em song sinh trùng tên là hiếm nhưng có thật).
     */
    void assertNotDuplicate(int parentId, StudentCreateRequest request) {
        if (skipDuplicateCheck(request)) return;
        studentRepository.findByParentId(parentId).stream()
                .filter(s -> sameProfile(s, request))
                .findFirst()
                .ifPresent(dup -> {
                    throw duplicate(dup, "for this parent");
                });
    }

    /** TC-C-01: a new parent account with a phone already on file is the same family; same confirm flag as above. */
    private void assertNotDuplicateByPhone(StudentCreateRequest request, Integer rootTenantId) {
        if (skipDuplicateCheck(request) || request.parentPhone() == null || request.parentPhone().isBlank()) return;
        String country = partnerRepository.findById(rootTenantId).map(Partner::getCountry).orElse(null);
        var wanted = PhoneCanonicalizer.toE164(request.parentPhone(), country);
        if (wanted.isEmpty()) return;
        studentRepository.findByRootTenantIdAndDateOfBirth(rootTenantId, request.dateOfBirth()).stream()
                .filter(s -> sameProfile(s, request) && s.getParent() != null
                        && wanted.equals(PhoneCanonicalizer.toE164(s.getParent().getPhone(), country)))
                .findFirst()
                .ifPresent(dup -> {
                    throw duplicate(dup, "for a parent with this phone number");
                });
    }

    private static boolean skipDuplicateCheck(StudentCreateRequest request) {
        return Boolean.TRUE.equals(request.confirmDuplicate()) || request.dateOfBirth() == null
                || request.fullName() == null;
    }

    private static boolean sameProfile(Student student, StudentCreateRequest request) {
        return request.dateOfBirth().equals(student.getDateOfBirth()) && student.getFullName() != null
                && squash(student.getFullName()).equalsIgnoreCase(squash(request.fullName()));
    }

    private static String squash(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }

    private static com.moovpark.moovparkbackend.exceptions.ConflictException duplicate(Student dup, String whose) {
        return new com.moovpark.moovparkbackend.exceptions.ConflictException("DUPLICATE_STUDENT",
                "A student with the same name and date of birth already exists " + whose + " (id "
                        + dup.getId() + "). Resubmit with confirmDuplicate=true to create it anyway.");
    }

    /**
     * Resolve center nhà của HS khi tạo:
     *   - Zone caller → ép = chính zone (HS thuộc nhà zone đó), bỏ qua input.
     *   - Root caller → branchId người dùng chọn, validate là con trực tiếp của root;
     *     null = HS cấp chuỗi (chưa gán chi nhánh).
     */
    private Integer resolveHomeBranch(ScopeInfo scope, Integer requestedBranchId) {
        if (scope.isZone()) return scope.zoneId();
        if (requestedBranchId == null) return null;
        if (!partnerRepository.existsByIdAndParentId(requestedBranchId, scope.rootTenantId())) {
            throw new BusinessException("Invalid branch or the branch does not belong to your center.");
        }
        // P4.3 (§11.3 luật 3): khách của đơn vị đối tác là của đối tác — root không tạo/chuyển
        //   học viên vào đó (chuyển học viên sang công ty khác là quyết định của hai bên, không
        //   phải một cú chọn trên form).
        operatingUnitService.assertRootMayOperate(true, requestedBranchId);
        return requestedBranchId;
    }

    /**
     * P4.5 (§11.7): học viên của cây CENTER luôn có chi nhánh nhà — trụ sở không có học viên
     * riêng. Chuỗi chỉ có một chi nhánh (CENTER một cơ sở, P4.7) thì gán luôn; nhiều chi nhánh
     * thì người ở trụ sở phải chọn. Cây COMPLEX để trống được (= tổ hợp).
     *
     * <p>Chỉ áp khi TẠO: sửa học viên giữ luật cũ của {@link #resolveHomeBranch}.</p>
     */
    private Integer requireCenterHomeBranch(Integer rootTenantId) {
        boolean center = partnerRepository.findById(rootTenantId).map(Partner::isCenter).orElse(false);
        if (!center) return null;
        var branches = partnerRepository.findByParentId(rootTenantId);
        if (branches.size() == 1) {
            Integer only = branches.get(0).getId();
            operatingUnitService.assertRootMayOperate(true, only);
            return only;
        }
        throw new BusinessException("Choose the student's home branch — a center's students belong to one of its branches.");
    }

    // ──────────────────── Update ────────────────────

    @Override
    @Transactional
    public void updateStudent(StudentUpdateRequest request, StudentAccessContext context) {
        Integer partnerId = context.partnerId();
        var scope = resolveScope(partnerId);
        var student = findWritableStudent(request.id(), partnerId);

        // Recheck quota khi HS chuyen TU trang thai khac VAO "Currently studying"
        // (nguoc lai khong an quota). Khong recheck o day = bypass tran qua update.
        if (StudentStatus.CURRENTLY_STUDYING.equals(request.status())
                && !StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus())) {
            quotaValidator.assertCanAdd(QuotaResource.STUDENT, partnerId);
        }

        assertNoDueChargesBeforeArchive(student, request.status());
        // TC-A-14: before/after of the sensitive student fields go to the request's audit row.
        com.moovpark.moovparkbackend.utils.AuditChangeContext.record("fullName", student.getFullName(), request.fullName());
        com.moovpark.moovparkbackend.utils.AuditChangeContext.record("status", student.getStatus(), request.status());
        student.setFullName(request.fullName());
        student.setGender(parseGender(request.gender()));
        student.setDateOfBirth(request.dateOfBirth());
        student.setStatus(request.status());
        student.setDescriptionJson(serializeDescriptions(request.descriptions()));

        // Re-assign "center nhà" — escape hatch của mô hình privacy-first:
        //   root chọn null → HS lên pool CẤP CHUỖI (mọi chi nhánh đăng ký được = học chéo);
        //   root chọn <id> → gán về 1 chi nhánh (resolveHomeBranch validate con của root).
        //   Zone caller: resolveHomeBranch ép = zone → KHÔNG tự ý đẩy HS ra pool / chuyển zone.
        Integer newBranchId = resolveHomeBranch(scope, request.branchId());
        com.moovpark.moovparkbackend.utils.AuditChangeContext.record("branchId", student.getBranchId(), newBranchId);
        student.setBranchId(newBranchId);

        updateParentInfo(student.getParent(), request);
        if (request.parentMarketingConsent() != null && student.getParent() != null) {
            winbackService.setConsent(student.getParent().getId(), request.parentMarketingConsent(), "STAFF");
        }

        log.info("Student updated: id={}, branchId={}", request.id(), student.getBranchId());
    }

    // ──────────────────── Toggle Status ────────────────────

    @Override
    @Transactional
    public void toggleStatus(Integer studentId, String status, StudentAccessContext context) {
        Integer partnerId = context.partnerId();
        if (!StudentStatus.isValid(status)) {
            throw new BusinessException("Invalid student status: " + status);
        }
        var student = findWritableStudent(studentId, partnerId);
        // Chuyen VAO "Currently studying" thi an quota -> recheck tran goi.
        if (StudentStatus.CURRENTLY_STUDYING.equals(status)
                && !StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus())) {
            quotaValidator.assertCanAdd(QuotaResource.STUDENT, partnerId);
        }
        assertNoDueChargesBeforeArchive(student, status);
        student.setStatus(status);
    }

    /**
     * TC-C-01: archiving or graduating a student with an unpaid tuition charge loses the
     * only place staff were tracking the debt. Keep the student active until the charge is
     * paid or cancelled — a deliberate data-entry order, not a permission gate.
     */
    private void assertNoDueChargesBeforeArchive(Student student, String newStatus) {
        if (!StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus())) return;
        if (!StudentStatus.NO_LONGER_STUDYING.equals(newStatus) && !StudentStatus.FINISH.equals(newStatus)) return;
        var due = tuitionChargeRepository.findByStudentIdInAndStatusOrderByCreatedAtDesc(
                List.of(student.getId()), com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus.DUE);
        if (!due.isEmpty()) {
            var total = due.stream().map(c -> c.getTotalAmount() == null ? java.math.BigDecimal.ZERO : c.getTotalAmount())
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            throw new BusinessException("STUDENT_HAS_DUE_CHARGES",
                    "Student has " + due.size() + " unpaid tuition charge(s) totalling " + total.stripTrailingZeros().toPlainString()
                            + ". Collect or cancel them before archiving.");
        }
    }

    // ──────────────────── Bulk Assign ────────────────────

    /**
     * WHY: Capacity check first, then assign — prevents partial assignments
     * where some students get in but others are rejected by capacity.
     */
    // bulkAssign() xoá hẳn (ROLE-AUDIT P0-12, Đợt D, 22/09/2026) — 0 client, xem
    // docs/security/ROLE-FIX-LOG.md.

    // ──────────────────── Withdraw ────────────────────

    @Override
    @Transactional
    public void withdrawClasses(WithdrawRequest request, StudentAccessContext context) {
        Integer partnerId = context.partnerId();
        assertStudentDelegation(resolveScope(partnerId), context);
        // TC-J-277: cross-tenant and unknown class ids must not silently no-op with 200.
        var studentClasses = studentClassRepository
                .findByStudentIdAndPartnerId(request.studentId(), partnerId);

        Set<Integer> withdrawClassIds = new HashSet<>(request.classIds());
        Set<Integer> enrolledClassIds = studentClasses.stream()
                .map(com.moovpark.moovparkbackend.models.StudentClass::getClassId)
                .collect(Collectors.toSet());
        for (Integer classId : withdrawClassIds) {
            if (!enrolledClassIds.contains(classId)) {
                throw new BusinessException("STUDENT_NOT_IN_CLASS",
                        "Student " + request.studentId() + " is not enrolled in class " + classId + ".");
            }
        }

        // Đơn đăng ký của học viên theo lớp — để rút lớp đi cùng thẻ, và không bỏ rút lớp
        // mà đơn đã bị huỷ. 1 query cho cả học viên, không query trong vòng lặp lớp.
        Map<Integer, List<RegistrationRequest>> registrationsByClass = registrationRepository
                .findByStudentId(request.studentId()).stream()
                .collect(Collectors.groupingBy(RegistrationRequest::getClassId));

        for (var sc : studentClasses) {
            boolean target = withdrawClassIds.contains(sc.getClassId());
            if (target == sc.isWithdrawn()) continue;

            List<RegistrationRequest> registrations = registrationsByClass.getOrDefault(sc.getClassId(), List.of());
            if (target) {
                // WHY khoá thẻ: trước đây chỉ lật cờ → học viên đã rút vẫn quét thẻ vào lớp được.
                revokePasses(registrations, MoovPassKey.REVOKE_REASON_WITHDRAWN);
                enrollmentService.withdraw(sc.getStudentId(), sc.getClassId(), "Withdrawn from the student screen", null);
            } else {
                // Đơn đã huỷ (nghỉ giữa khoá qua luồng huỷ đơn) thì không "bỏ rút" bằng đường này —
                // lớp đó phải đăng ký lại. Giữ nguyên cờ rút thay vì ném lỗi để không chặn các lớp khác
                // trong cùng yêu cầu.
                boolean hasLiveRegistration = registrations.stream().anyMatch(RegistrationRequest::isConfirmed);
                if (!registrations.isEmpty() && !hasLiveRegistration) continue;
                // WHY: trigger DB chặn "reactivate" ghi danh của lớp đang huỷ/đã đóng (không nhận
                // ghi danh mới) và ném lỗi -> 500 cho cả yêu cầu. Giữ cờ rút, các lớp khác vẫn xử lý.
                boolean classOpen = classRepository.findById(sc.getClassId())
                        .map(com.moovpark.moovparkbackend.models.ClassEntity::isAcceptingEnrollments)
                        .orElse(true);
                if (!classOpen) continue;
                restorePasses(registrations);
                enrollmentService.restore(sc.getStudentId(), sc.getClassId(), null);
            }
        }

        log.info("Withdrawal updated: student={}, classes={}", request.studentId(), request.classIds());
    }

    private void revokePasses(List<RegistrationRequest> registrations, String reason) {
        for (RegistrationRequest registration : registrations) {
            for (MoovPassKey pass : moovPassKeyRepository.findByRegistrationRequestId(registration.getId())) {
                pass.revoke(reason);
            }
        }
    }

    private void restorePasses(List<RegistrationRequest> registrations) {
        for (RegistrationRequest registration : registrations) {
            for (MoovPassKey pass : moovPassKeyRepository.findByRegistrationRequestId(registration.getId())) {
                pass.restore();
            }
        }
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    /**
     * READ scope: zone xem được HS "nhà" + "khách" (đang ở zone mình);
     * root xem toàn pool. Dùng cho getStudent (detail).
     */
    private Student findReadableStudent(Integer studentId, Integer partnerId) {
        var scope = resolveScope(partnerId);
        var opt = scope.isZone()
                ? studentRepository.findByIdInZoneScope(studentId, scope.zoneId())
                : studentRepository.findByIdAndRootTenantId(studentId, scope.rootTenantId());
        return opt.orElseThrow(() -> new ResourceNotFoundException("Student not found."));
    }

    /**
     * WRITE scope: zone chỉ sửa HS "nhà" của mình (branch_id = zone) — KHÔNG sửa
     * HS khách (nhà ở zone khác, chỉ đang học lớp mình). Root sửa toàn pool.
     * WHY chặt hơn read: tránh zone này sửa thông tin HS "nhà" của zone khác.
     */
    private Student findWritableStudent(Integer studentId, Integer partnerId) {
        var scope = resolveScope(partnerId);
        var opt = scope.isZone()
                ? studentRepository.findByIdAndBranchId(studentId, scope.zoneId())
                : studentRepository.findByIdAndRootTenantId(studentId, scope.rootTenantId());
        Student student = opt.orElseThrow(() -> new ResourceNotFoundException("Student not found or not editable."));
        // P4.3 (§11.3 luật 3): học viên "nhà" ở đơn vị đối tác — root chỉ xem, không sửa.
        if (!scope.isZone()) {
            operatingUnitService.assertRootMayOperate(true, student.getBranchId());
        }
        return student;
    }

    /** Node con do công ty khác vận hành — học viên nhà ở đó thì root chỉ xem (cờ editable). */
    private Set<Integer> partnerRunNodeIds(ScopeInfo scope) {
        if (scope.isZone()) return Set.of();
        Set<Integer> ids = new HashSet<>();
        partnerRepository.findByParentId(scope.rootTenantId()).stream()
                .filter(p -> p.getOperatedBy() == com.moovpark.moovparkbackend.models.enums.OperatedBy.THIRD_PARTY)
                .forEach(p -> ids.add(p.getId()));
        return ids;
    }

    /**
     * Dual-mode parent resolution:
     * - parentId present → validate existing parent
     * - parentId absent → create User + Parent
     */
    private int resolveParent(StudentCreateRequest req, int partnerId) {
        if (req.parentId() != null) {
            return resolveExistingParent(req.parentId(), partnerId);
        }
        return createNewParent(req, partnerId);
    }

    /**
     * Resolve & validate parent thuoc cung tenant cua caller.
     *
     * <p>WHY relax 2-tier check (V20260516 — root tenant model):
     *   Sau migration, parent SHOULD anchor o root (parent.partnerId =
     *   rootTenantId). Tuy nhien legacy data van con parent.partnerId =
     *   zone.id (created truoc migration boi PARTNER zone admin).
     *
     *   Caller pass partnerId = rootTenantId (da promote o resolveScope).
     *   Cho phep parent thuoc 1 trong 2:
     *     1. parent.partnerId == rootTenantId  (post-migration, anchored o root).
     *     2. parent.partner.parentId == rootTenantId  (legacy, anchored o zone leaf
     *        thuoc cung Complex). Du sao parent VAN o trong tenant cua caller.
     *
     *   Cung pattern voi CourseRepository.findByPartnerId va
     *   ClassScheduleRepository.findByParentAndPartnerAndDateRange.</p>
     */
    private int resolveExistingParent(Integer parentId, int rootTenantId) {
        boolean exists = parentRepository.findById(parentId)
                .map(p -> {
                    if (p.getPartnerId() == rootTenantId) return true;
                    // Legacy: parent anchored o zone leaf -> check parent zone's parent = rootTenant.
                    return p.getPartner() != null
                            && p.getPartner().getParentId() != null
                            && p.getPartner().getParentId().equals(rootTenantId);
                })
                .orElse(false);
        if (!exists) {
            throw new BusinessException("Selected parent does not exist.");
        }
        return parentId;
    }

    private int createNewParent(StudentCreateRequest req, int partnerId) {
        if (req.parentFullName() == null || req.parentFullName().isBlank()) {
            throw new BusinessException("Parent name is required when creating a new parent.");
        }
        String country = partnerRepository.findById(partnerId)
                .map(com.moovpark.moovparkbackend.models.Partner::getCountry).orElse(null);

        // Đợt A (MIGRATION_CENTER_PLAN A1): không còn mật khẩu mặc định chung. Staff bỏ trống
        // mật khẩu (form admin, convert lead) → tài khoản CHƯA kích hoạt + mã/link kích hoạt.
        // Staff gõ mật khẩu (đưa tận tay) → nhánh cũ bên dưới.
        if (req.password() == null || req.password().isBlank()) {
            return parentProvisioningService.provision(
                    req.parentFullName(), req.parentPhone(), req.parentEmail(), req.parentAddress(),
                    partnerId, country, null).getId();
        }

        // Không email (PH chỉ có SĐT) → username = SĐT E.164, cùng quy tắc với luồng tạo hộ.
        String username = (req.userName() == null || req.userName().isBlank())
                ? parentProvisioningService.usernameFor(req.parentEmail(), req.parentPhone(), country)
                : req.userName().trim();
        guardNewParentFields(username);

        // 1. Create User account
        var user = User.builder()
                .username(username)
                .password(passwordEncoder.encode(req.password()))
                .email(req.parentEmail())
                .fullName(req.parentFullName())
                .roles(Set.of(UserRole.PARENT))
                .build();
        userRepository.save(user);

        // 2. Create Parent linked to User
        var parent = Parent.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .fullName(req.parentFullName())
                .phone(req.parentPhone())
                .email(req.parentEmail())
                .address(req.parentAddress())
                .build();
        parentRepository.save(parent);

        return parent.getId();
    }

    private void guardNewParentFields(String username) {
        if (username == null || username.isBlank()) {
            throw new BusinessException("Username is required when creating a new parent.");
        }
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException("Username '%s' is already taken.".formatted(username));
        }
    }

    private Student buildStudent(StudentCreateRequest req, int rootTenantId, int parentId, Integer branchId) {
        // WHY rootTenantId thay vi partnerId?
        //   -> Sau V20260514, Student thuoc Complex/Center root pool. Caller phai
        //      resolve partnerId(JWT) -> rootTenantId truoc khi goi.
        // branchId (P5): center nhà — null neu HS cap chuoi.
        return Student.builder()
                .fullName(req.fullName())
                .gender(parseGender(req.gender()))
                .dateOfBirth(req.dateOfBirth())
                .status(req.status() != null ? req.status() : StudentStatus.CURRENTLY_STUDYING)
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .parentId(parentId)
                .descriptionJson(serializeDescriptions(req.descriptions()))
                .build();
    }

    private void updateParentInfo(Parent parent, StudentUpdateRequest req) {
        if (parent == null) return;
        parent.setFullName(req.parentFullName());
        parent.setPhone(req.parentPhone());
        parent.setEmail(req.parentEmail());
        parent.setAddress(req.parentAddress());
    }

    private Gender parseGender(String gender) {
        if (gender == null) return Gender.MALE;
        return switch (gender.toLowerCase()) {
            case "female" -> Gender.FEMALE;
            default -> Gender.MALE;
        };
    }

    private List<StudentResponse.DescriptionItem> parseDescriptions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to parse description JSON: {}", e.getMessage());
            return List.of();
        }
    }

    private String serializeDescriptions(List<StudentResponse.DescriptionItem> descriptions) {
        if (descriptions == null || descriptions.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(descriptions);
        } catch (Exception e) {
            log.warn("Failed to serialize descriptions: {}", e.getMessage());
            return null;
        }
    }

    private StudentResponse.StudentSummary toSummary(Student s, ScopeInfo scope, Set<Integer> partnerRunNodeIds) {
        // editable: zone chỉ sửa HS "nhà" (branch_id = zone); root sửa tất cả, trừ HS nhà ở đơn vị
        //   do đối tác vận hành (P4.3 — findWritableStudent chặn cùng luật).
        boolean editable = scope.isZone()
                ? java.util.Objects.equals(scope.zoneId(), s.getBranchId())
                : !partnerRunNodeIds.contains(s.getBranchId());
        var classList = s.getStudentClasses().stream()
                .map(sc -> new StudentResponse.ClassInfo(
                        sc.getClassId(),
                        sc.getClassEntity() != null ? sc.getClassEntity().getClassName() : null,
                        sc.isWithdrawn(),
                        sc.getStatus() != null ? sc.getStatus().name() : null
                ))
                .toList();

        var classNames = classList.stream()
                .map(StudentResponse.ClassInfo::className)
                .filter(n -> n != null)
                .toList();

        return new StudentResponse.StudentSummary(
                s.getId(),
                s.getFullName(),
                s.getDateOfBirth(),
                s.getStatus(),
                s.getStudentClasses().stream().allMatch(StudentClass::isWithdrawn),
                String.join(", ", classNames),
                s.getStudentClasses().stream().map(StudentClass::getClassId).toList(),
                s.getStudentClasses().stream().filter(StudentClass::isWithdrawn).map(StudentClass::getClassId).toList(),
                s.getParent() != null ? s.getParent().getFullName() : "—",
                s.getParent() != null ? s.getParent().getPhone() : "—",
                s.getParent() != null ? s.getParent().getEmail() : "—",
                s.getBranchId(),
                editable,
                classList
        );
    }
}
