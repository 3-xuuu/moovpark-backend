package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.*;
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

    @Override
    @Transactional(readOnly = true)
    public List<StudentListItem> searchStudents(Integer partnerId, String searchTerm) {
        List<Student> students = studentRepository.findByRootTenantId(partnerId);
        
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

        // TODO[v2]: Sau V20260514, Staff = thuoc root (nguoi dung confirm
        // "1 reception o complex"). partnerId truyen vao day phai LA rootTenantId.
        // Verify: ReceptionController.getPartnerIdFromAuth() resolve to root, not zone.
        Student student = Student.builder()
                .fullName(request.fullName())
                .dateOfBirth(request.dateOfBirth())
                .status(request.status())
                .rootTenantId(partnerId)
                .parentId(actualParentId)
                .descriptionJson(request.descriptions() != null ? request.descriptions().toString() : "[]")
                .build();
        
        return studentRepository.save(student);
    }

    @Override
    @Transactional(readOnly = true)
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        List<ClassEntity> classes = classRepository.findByPartnerId(partnerId);
        List<Student> students = studentRepository.findByRootTenantId(partnerId);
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
        String[] parts = request.userId().split("-");
        String type = parts[0];
        Integer actualId = Integer.parseInt(parts[1]);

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
