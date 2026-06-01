package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.Gender;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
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
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;
    private final PlanQuotaValidator quotaValidator;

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
    public List<StudentResponse.ParentSummary> listParents(Integer partnerId) {
        return parentRepository.findByPartnerId(partnerId)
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
    public List<StudentResponse.ParentSummary> searchParents(Integer partnerId, String search, int limit) {
        String normalized = (search == null) ? "" : search.trim();
        int safeLimit = Math.min(Math.max(limit, 1), 50); // chan abuse: cap 50 ket qua.
        return parentRepository
                .searchByPartnerId(partnerId, normalized, org.springframework.data.domain.PageRequest.of(0, safeLimit))
                .stream()
                .map(p -> new StudentResponse.ParentSummary(p.getId(), p.getFullName(), p.getPhone(), p.getEmail()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentResponse.StudentSummary> listStudents(Integer partnerId) {
        var scope = resolveScope(partnerId);
        // Zone view: list HS enrolled vao class cua zone (qua StudentClass).
        // Root view: list toan pool theo rootTenantId.
        var students = scope.isZone()
                ? studentRepository.findEnrolledInZone(scope.zoneId())
                : studentRepository.findWithDetailsByRootTenantId(scope.rootTenantId());
        // WHY LinkedHashSet: dedupe o app layer sau JOIN FETCH (Hibernate cartesian
        // co the tao duplicate row khi fetch nhieu OneToMany cung luc).
        return new java.util.LinkedHashSet<>(students)
                .stream()
                .map(this::toSummary)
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
    public Page<StudentResponse.StudentSummary> pageStudents(Integer partnerId, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();

        // Dual-mode: zone caller (PARTNER) -> scope theo enrollment;
        //            root caller (CENTER/COMPLEX) -> scope theo rootTenantId.
        var scope = resolveScope(partnerId);
        Page<Integer> idPage = scope.isZone()
                ? studentRepository.pageStudentIdsInZone(scope.zoneId(), normalizedSearch, pageable)
                : studentRepository.pageStudentIds(scope.rootTenantId(), normalizedSearch, pageable);
        if (idPage.isEmpty()) {
            return new PageImpl<>(java.util.List.of(), pageable, idPage.getTotalElements());
        }

        List<Integer> orderedIds = idPage.getContent();
        List<Student> students = studentRepository.findWithDetailsByIdIn(orderedIds);

        // Reorder per page 1's IDs (preserve sort + handle JOIN FETCH duplicates).
        Map<Integer, Student> byId = students.stream()
                .collect(Collectors.toMap(Student::getId, s -> s, (a, b) -> a));

        List<StudentResponse.StudentSummary> summaries = orderedIds.stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(this::toSummary)
                .toList();

        return new PageImpl<>(summaries, pageable, idPage.getTotalElements());
    }

    // ──────────────────── Detail ────────────────────

    @Override
    @Transactional(readOnly = true)
    public StudentResponse.StudentDetail getStudent(Integer studentId, Integer partnerId) {
        var student = findOwnedStudent(studentId, partnerId);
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
                descriptions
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
    public void createStudent(StudentCreateRequest request, Integer partnerId) {
        // Quota gate (plan_limits): chan khi cham tran HS cua goi truoc khi ghi DB.
        quotaValidator.assertCanAdd(QuotaResource.STUDENT, partnerId);
        // WHY resolveScope khi tao moi?
        //   -> PARTNER (zone) tao HS thi rootTenantId phai la PARENT cua zone
        //      (= Complex/Center), KHONG phai zone id. Su dung scope.rootTenantId
        //      dam bao student luon vao pool cua root.
        var scope = resolveScope(partnerId);
        int parentId = resolveParent(request, scope.rootTenantId());
        var student = buildStudent(request, scope.rootTenantId(), parentId);
        studentRepository.save(student);
        log.info("Student created: name={}, rootTenantId={}", request.fullName(), scope.rootTenantId());
    }

    // ──────────────────── Update ────────────────────

    @Override
    @Transactional
    public void updateStudent(StudentUpdateRequest request, Integer partnerId) {
        var student = findOwnedStudent(request.id(), partnerId);

        student.setFullName(request.fullName());
        student.setGender(parseGender(request.gender()));
        student.setDateOfBirth(request.dateOfBirth());
        student.setStatus(request.status());
        student.setDescriptionJson(serializeDescriptions(request.descriptions()));

        updateParentInfo(student.getParent(), request);

        log.info("Student updated: id={}", request.id());
    }

    // ──────────────────── Toggle Status ────────────────────

    @Override
    @Transactional
    public void toggleStatus(Integer studentId, String status, Integer partnerId) {
        var student = findOwnedStudent(studentId, partnerId);
        student.setStatus(status);
    }

    // ──────────────────── Bulk Assign ────────────────────

    /**
     * WHY: Capacity check first, then assign — prevents partial assignments
     * where some students get in but others are rejected by capacity.
     */
    @Override
    @Transactional
    public void bulkAssign(BulkAssignRequest request, Integer partnerId) {
        var clazz = classRepository.findByIdAndPartnerId(request.classId(), partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found."));

        validateCapacity(clazz, request.studentIds().size());

        for (Integer studentId : request.studentIds()) {
            assignStudentToClass(studentId, request.classId(), partnerId);
        }

        log.info("Bulk assigned {} students to class {}", request.studentIds().size(), request.classId());
    }

    // ──────────────────── Withdraw ────────────────────

    @Override
    @Transactional
    public void withdrawClasses(WithdrawRequest request, Integer partnerId) {
        var studentClasses = studentClassRepository
                .findByStudentIdAndPartnerId(request.studentId(), partnerId);

        Set<Integer> withdrawClassIds = new HashSet<>(request.classIds());

        for (var sc : studentClasses) {
            sc.setWithdrawn(withdrawClassIds.contains(sc.getClassId()));
        }

        log.info("Withdrawal updated: student={}, classes={}", request.studentId(), request.classIds());
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private Student findOwnedStudent(Integer studentId, Integer partnerId) {
        // Resolve scope vi partnerId co the la zone OR root tuy role caller.
        var scope = resolveScope(partnerId);
        return studentRepository.findByIdAndRootTenantId(studentId, scope.rootTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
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
        guardNewParentFields(req);

        // 1. Create User account
        var user = User.builder()
                .username(req.userName())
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

    private void guardNewParentFields(StudentCreateRequest req) {
        if (req.userName() == null || req.userName().isBlank()) {
            throw new BusinessException("Username is required when creating a new parent.");
        }
        if (req.password() == null || req.password().isBlank()) {
            throw new BusinessException("Password is required when creating a new parent.");
        }
        if (userRepository.existsByUsername(req.userName())) {
            throw new BusinessException("Username '%s' is already taken.".formatted(req.userName()));
        }
    }

    private Student buildStudent(StudentCreateRequest req, int rootTenantId, int parentId) {
        // WHY rootTenantId thay vi partnerId?
        //   -> Sau V20260514, Student thuoc Complex/Center root pool. Caller phai
        //      resolve partnerId(JWT) -> rootTenantId truoc khi goi.
        return Student.builder()
                .fullName(req.fullName())
                .gender(parseGender(req.gender()))
                .dateOfBirth(req.dateOfBirth())
                .status(req.status() != null ? req.status() : StudentStatus.CURRENTLY_STUDYING)
                .rootTenantId(rootTenantId)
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

    private void validateCapacity(ClassEntity clazz, int newStudentCount) {
        if (clazz.getCapacity() == null) return;
        int current = studentClassRepository.countActiveByClassId(clazz.getId());
        if (current + newStudentCount > clazz.getCapacity()) {
            throw new BusinessException(
                    "Class '%s' has reached its capacity (%d/%d)."
                            .formatted(clazz.getClassName(), current, clazz.getCapacity()));
        }
    }

    private void assignStudentToClass(Integer studentId, Integer classId, Integer partnerId) {
        // Guard: student must belong to this root tenant
        if (studentRepository.findByIdAndRootTenantId(studentId, partnerId).isEmpty()) {
            return; // Skip silently like legacy .NET behavior
        }

        // Guard: already assigned → skip
        if (studentClassRepository.existsByStudentIdAndClassId(studentId, classId)) {
            return;
        }

        studentClassRepository.save(StudentClass.builder()
                .studentId(studentId)
                .classId(classId)
                .registrationDate(LocalDateTime.now())
                .build());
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

    private StudentResponse.StudentSummary toSummary(Student s) {
        var classList = s.getStudentClasses().stream()
                .map(sc -> new StudentResponse.ClassInfo(
                        sc.getClassId(),
                        sc.getClassEntity() != null ? sc.getClassEntity().getClassName() : null,
                        sc.isWithdrawn()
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
                classList
        );
    }
}
