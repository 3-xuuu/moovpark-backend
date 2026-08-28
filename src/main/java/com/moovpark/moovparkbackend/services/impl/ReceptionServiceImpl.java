package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.*;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.ReceptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReceptionServiceImpl implements ReceptionService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final ClassRepository classRepository;
    private final UserRepository userRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final RegistrationRequestRepository registrationRepository;
    private final PartnerRepository partnerRepository;
    
    private final PasswordEncoder passwordEncoder;

    /**
     * Scope caller cho Reception. Sau branch delegation P1, staff có thể neo ở ZONE
     * (staff.partnerId = zoneId) chứ không chỉ root như giả định ban đầu.
     *
     * WHY cần branch: HS neo ở root_tenant_id = root. Nếu zone-staff gọi
     * findByRootTenantId(zoneId) → RỖNG (không phải leak, mà KHÔNG thấy HS nào).
     * Mirror cách MoovPassKeyServiceImpl P3 đã xử lý.
     *
     * @param rootTenantId Complex/Center cha (nơi neo HS).
     * @param zoneId       zone id nếu caller là chi nhánh; null nếu root.
     * @param isZone       caller là chi nhánh con (PARTNER leaf).
     */
    private record ReceptionScope(Integer rootTenantId, Integer zoneId, boolean isZone) {}

    private ReceptionScope resolveScope(Integer partnerId) {
        var partner = partnerRepository.findById(partnerId).orElse(null);
        boolean isZone = partner != null && partner.getParentId() != null
                && !partner.isCenter() && !partner.isComplex();
        return isZone
                ? new ReceptionScope(partner.getParentId(), partnerId, true)
                : new ReceptionScope(partnerId, null, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentListItem> searchStudents(Integer partnerId, String searchTerm) {
        var scope = resolveScope(partnerId);
        // Zone-staff: HS "nhà" (branch_id=zone) + "khách" (enroll lớp zone). Root: toàn pool.
        List<Student> students = scope.isZone()
                ? studentRepository.findInZoneScope(scope.zoneId())
                : studentRepository.findByRootTenantId(scope.rootTenantId());

        return students.stream()
                .filter(s -> searchTerm == null || s.getFullName().toLowerCase().contains(searchTerm.toLowerCase()))
                .map(s -> new StudentListItem(
                        s.getId(),
                        s.getFullName(),
                        s.getDateOfBirth(),
                        s.getStudentClasses().stream()
                                .map(sc -> sc.getClassEntity() != null ? sc.getClassEntity().getClassName() : "")
                                .collect(Collectors.joining(", ")),
                        s.getStudentClasses().stream().map(StudentClass::getClassId).toList(),
                        s.getStatus(),
                        s.getParent() != null ? s.getParent().getFullName() : "—",
                        s.getParent() != null ? s.getParent().getPhone() : "—",
                        s.getParent() != null ? s.getParent().getEmail() : "—"
                ))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Student createStudent(Integer partnerId, StudentCreateRequest request) {
        Integer actualParentId;
        
        if (request.parentId() != null) {
            assertParentInScope(request.parentId(), resolveScope(partnerId));
            actualParentId = request.parentId();
        } else {
            User user = User.builder()
                    .username(request.userName())
                    .password(passwordEncoder.encode(request.password()))
                    .email(request.parentEmail())
                    .fullName(request.parentFullName())
                    .isActive(true)
                    .build();
            userRepository.save(user);

            Parent parent = Parent.builder()
                    .userId(user.getId())
                    .partnerId(partnerId)
                    .fullName(request.parentFullName())
                    .phone(request.parentPhone())
                    .email(request.parentEmail())
                    .address(request.parentAddress())
                    .build();
            parentRepository.save(parent);
            actualParentId = parent.getId();
        }

        // Anchor đúng theo scope (branch delegation P5): HS LUÔN neo root_tenant_id =
        // root (pool chung, cho học chéo). Zone-staff tạo → branch_id = zone ("nhà");
        // root-staff tạo → branch_id = null (cấp chuỗi). Trước đây set rootTenantId =
        // partnerId thẳng → zone-staff tạo ra HS rootTenantId=zone (vô hình ở pool root).
        var scope = resolveScope(partnerId);
        Student student = Student.builder()
                .fullName(request.fullName())
                .dateOfBirth(request.dateOfBirth())
                .status(request.status())
                .rootTenantId(scope.rootTenantId())
                .branchId(scope.zoneId())
                .parentId(actualParentId)
                .descriptionJson(request.descriptions() != null ? request.descriptions().toString() : "[]")
                .build();
        
        return studentRepository.save(student);
    }

    @Override
    @Transactional(readOnly = true)
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        var scope = resolveScope(partnerId);
        // classes/parents: findByPartnerId đã có scope cha-con → đúng cho cả root lẫn zone.
        // students: phải branch theo caller (xem resolveScope) kẻo zone-staff thấy rỗng.
        List<ClassEntity> classes = classRepository.findByPartnerId(partnerId);
        List<Student> students = scope.isZone()
                ? studentRepository.findInZoneScope(scope.zoneId())
                : studentRepository.findByRootTenantId(scope.rootTenantId());
        List<Parent> parents = parentRepository.findByPartnerId(partnerId);

        List<UserSelection> userSelections = new ArrayList<>();
        students.forEach(s -> userSelections.add(new UserSelection("stu-" + s.getId(), s.getFullName() + " (Student)")));
        parents.forEach(p -> userSelections.add(new UserSelection("par-" + p.getId(), p.getFullName() + " (Parent)")));

        List<ClassSelection> classSelections = classes.stream()
                .map(c -> new ClassSelection(c.getId(), c.getClassName()))
                .collect(Collectors.toList());

        return new GenerateFormData(userSelections, classSelections);
    }

    @Override
    @Transactional
    public String generateMoovPassKey(Integer partnerId, GenerateMoovPassRequest request) {
        String[] parts = request.userId() == null ? new String[0] : request.userId().split("-");
        if (parts.length != 2 || !(parts[0].equals("stu") || parts[0].equals("par"))) {
            throw new IllegalArgumentException("Invalid MoovPass user id.");
        }
        String type = parts[0];
        Integer actualId;
        try {
            actualId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid MoovPass user id.", ex);
        }

        var scope = resolveScope(partnerId);
        if (type.equals("stu")) {
            assertStudentInScope(actualId, scope);
        } else {
            assertParentInScope(actualId, scope);
        }
        if (request.passCategory() == 2) {
            if (request.classId() == null) {
                throw new IllegalArgumentException("Class is required for a class pass.");
            }
            assertClassInScope(request.classId(), scope);
        }

        String key = generateUniqueKey();

        MoovPassKey passKey = MoovPassKey.builder()
                .partnerId(partnerId)
                .classId(request.passCategory() == 2 ? request.classId() : null)
                .studentId(type.equals("stu") ? actualId : null)
                .parentId(type.equals("par") ? actualId : null)
                .passCategory(request.passCategory())
                .passType(request.passCategory() == 1 ? 1 : 2)
                .remainingSessions(request.quantity())
                .keyCode(key)
                .generatedAt(LocalDateTime.now())
                .build();
        
        moovPassKeyRepository.save(passKey);
        return key;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegistrationRequestDetail> listRegistrationRequests(Integer partnerId) {
        return registrationRepository.findByPartnerId(partnerId)
                .stream().map(this::mapToDetail).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationRequestDetail getRequestDetail(Integer requestId, Integer partnerId) {
        return mapToDetail(findOwnedRequest(requestId, partnerId));
    }

    @Override
    @Transactional
    public void saveRequest(Integer partnerId, RegistrationRequest request) {
        var scope = resolveScope(partnerId);
        Student student = assertStudentInScope(request.getStudentId(), scope);
        assertClassInScope(request.getClassId(), scope);
        if (request.getParentId() != null) {
            assertParentInScope(request.getParentId(), scope);
            if (!request.getParentId().equals(student.getParentId())) {
                throw new ForbiddenException("Parent does not own the selected student.");
            }
        } else {
            request.setParentId(student.getParentId());
        }
        if (registrationRepository.existsByStudentIdAndClassId(request.getStudentId(), request.getClassId())) {
             throw new IllegalStateException("Student already assigned to this class");
        }
        request.setPartnerId(partnerId);
        request.setCreatedAt(LocalDateTime.now());
        registrationRepository.save(request);
    }

    @Override
    @Transactional
    public void deleteRequest(Integer requestId, Integer partnerId) {
        registrationRepository.delete(findOwnedRequest(requestId, partnerId));
    }

    private RegistrationRequest findOwnedRequest(Integer requestId, Integer partnerId) {
        RegistrationRequest req = registrationRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Registration request not found."));

        boolean isOwner = req.getPartnerId().equals(partnerId);
        boolean isParent = partnerRepository.findById(req.getPartnerId())
                .map(p -> partnerId.equals(p.getParentId()))
                .orElse(false);

        if (!isOwner && !isParent) {
            throw new IllegalArgumentException("You are not authorized to access this registration request.");
        }
        return req;
    }

    private Student assertStudentInScope(Integer studentId, ReceptionScope scope) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Student not found."));
        boolean visible = scope.rootTenantId().equals(student.getRootTenantId());
        if (visible && scope.isZone()) {
            visible = scope.zoneId().equals(student.getBranchId())
                    || student.getStudentClasses().stream()
                    .filter(sc -> !sc.isWithdrawn())
                    .anyMatch(sc -> sc.getClassEntity() != null
                            && scope.zoneId().equals(sc.getClassEntity().getPartnerId()));
        }
        if (!visible) {
            throw new ForbiddenException("Student is outside your reception scope.");
        }
        return student;
    }

    private Parent assertParentInScope(Integer parentId, ReceptionScope scope) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new IllegalArgumentException("Parent not found."));
        if (!partnerBelongsToRoot(parent.getPartnerId(), scope.rootTenantId())) {
            throw new ForbiddenException("Parent is outside your reception scope.");
        }
        return parent;
    }

    private ClassEntity assertClassInScope(Integer classId, ReceptionScope scope) {
        ClassEntity classEntity = classRepository.findById(classId)
                .orElseThrow(() -> new IllegalArgumentException("Class not found."));
        boolean allowed = scope.isZone()
                ? scope.zoneId().equals(classEntity.getPartnerId())
                : partnerBelongsToRoot(classEntity.getPartnerId(), scope.rootTenantId());
        if (!allowed) {
            throw new ForbiddenException("Class is outside your reception scope.");
        }
        return classEntity;
    }

    private boolean partnerBelongsToRoot(Integer candidatePartnerId, Integer rootTenantId) {
        if (rootTenantId.equals(candidatePartnerId)) {
            return true;
        }
        return partnerRepository.findById(candidatePartnerId)
                .map(candidate -> rootTenantId.equals(candidate.getParentId()))
                .orElse(false);
    }

    private RegistrationRequestDetail mapToDetail(RegistrationRequest r) {
        return new RegistrationRequestDetail(
                r.getId(),
                r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : "Unknown",
                r.getClassId(),
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : "Unknown",
                r.getParentId(),
                r.getParent() != null ? r.getParent().getFullName() : "Unknown",
                r.getCreatedAt(),
                r.getStatus() != null ? r.getStatus().name() : "PENDING",
                r.getNote()
        );
    }

    private String generateUniqueKey() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }
}
