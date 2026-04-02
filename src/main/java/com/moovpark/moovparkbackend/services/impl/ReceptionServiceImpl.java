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
    
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<StudentListItem> searchStudents(Integer partnerId, String searchTerm) {
        List<Student> students = studentRepository.findByPartnerId(partnerId);
        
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
        
        if (request.getParentId() != null) {
            actualParentId = request.getParentId().intValue();
        } else {
            User user = User.builder()
                    .username(request.getUserName())
                    .password(passwordEncoder.encode(request.getPassword()))
                    .email(request.getParentEmail())
                    .fullName(request.getParentFullName())
                    .isActive(true)
                    .build();
            userRepository.save(user);
            
            Parent parent = Parent.builder()
                    .userId(user.getId())
                    .partnerId(partnerId)
                    .fullName(request.getParentFullName())
                    .phone(request.getParentPhone())
                    .email(request.getParentEmail())
                    .address(request.getParentAddress())
                    .build();
            parentRepository.save(parent);
            actualParentId = parent.getId();
        }

        Student student = Student.builder()
                .fullName(request.getFullName())
                .dateOfBirth(request.getDateOfBirth() != null ? request.getDateOfBirth().toLocalDate() : null)
                .status(request.getStatus())
                .partnerId(partnerId)
                .parentId(actualParentId)
                .descriptionJson(request.getDescriptions() != null ? request.getDescriptions().toString() : "[]") // mapped to string directly
                .build();
        
        return studentRepository.save(student);
    }

    @Override
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        List<ClassEntity> classes = classRepository.findByPartnerId(partnerId);
        List<Student> students = studentRepository.findByPartnerId(partnerId);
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
        String[] parts = request.getUserId().split("-");
        String type = parts[0];
        Integer actualId = Integer.parseInt(parts[1]);

        String key = generateUniqueKey();
        
        MoovPassKey passKey = MoovPassKey.builder()
                .partnerId(partnerId)
                .classId(request.getPassCategory() == 2 ? request.getClassId().intValue() : null)
                .studentId(type.equals("stu") ? actualId : null)
                .parentId(type.equals("par") ? actualId : null)
                .passCategory(request.getPassCategory())
                .passType(request.getPassCategory() == 1 ? 1 : 2)
                .remainingSessions(request.getQuantity())
                .keyCode(key)
                .generatedAt(LocalDateTime.now())
                .build();
        
        moovPassKeyRepository.save(passKey);
        return key;
    }

    @Override
    public List<RegistrationRequestDetail> listRegistrationRequests(Integer partnerId) {
        return registrationRepository.findByPartnerId(partnerId)
                .stream().map(this::mapToDetail).collect(Collectors.toList());
    }

    @Override
    public RegistrationRequestDetail getRequestDetail(Integer requestId, Integer partnerId) {
        RegistrationRequest req = registrationRepository.findById(requestId)
                .filter(r -> r.getPartnerId().equals(partnerId))
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));
        return mapToDetail(req);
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
        RegistrationRequest req = registrationRepository.findById(requestId)
                .filter(r -> r.getPartnerId().equals(partnerId))
                .orElseThrow(() -> new IllegalArgumentException("Request not found."));
        registrationRepository.delete(req);
    }

    private RegistrationRequestDetail mapToDetail(RegistrationRequest r) {
        return new RegistrationRequestDetail(
                r.getId(),
                r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : "Unknown",
                r.getClassId(),
                r.getClazz() != null ? r.getClazz().getClassName() : "Unknown",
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
