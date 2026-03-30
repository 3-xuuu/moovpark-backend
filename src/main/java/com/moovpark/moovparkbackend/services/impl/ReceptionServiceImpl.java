package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.ReceptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReceptionServiceImpl implements ReceptionService {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final UserRepository userRepository;
    private final MoovPassKeyRepository moovPassKeyRepository;
    private final RegistrationRequestRepository registrationRepository;
    
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Override
    public List<StudentListItem> searchStudents(Integer partnerId, String searchTerm) {
        // Simple search logic for now — can be expanded with Specification if needed
        List<Student> students = studentRepository.findByPartnerId(partnerId);
        
        return students.stream()
                .filter(s -> searchTerm == null || s.getFullName().toLowerCase().contains(searchTerm.toLowerCase()))
                .map(s -> new StudentListItem(
                        s.getId(),
                        s.getFullName(),
                        s.getDateOfBirth(),
                        s.getStudentClasses().stream()
                                .map(sc -> sc.getClazz() != null ? sc.getClazz().getClassName() : "")
                                .collect(Collectors.joining(", ")),
                        s.getStudentClasses().stream().map(sc -> sc.getClassId()).toList(),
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
            // Create new User and Parent
            User user = new User();
            user.setId(UUID.randomUUID().toString());
            user.setUsername(request.getUserName());
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            user.setEmail(request.getParentEmail());
            user.setFullName(request.getParentFullName());
            user.setActive(true);
            userRepository.save(user);
            
            // Note: C# code adds "Parent" role here. Spring Security roles managed elsewhere.
            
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

        String descriptionJson = "";
        try {
            descriptionJson = objectMapper.writeValueAsString(request.getDescriptions());
        } catch (JsonProcessingException e) {
            log.error("Error serializing student descriptions", e);
        }

        Student student = Student.builder()
                .fullName(request.getFullName())
                .dateOfBirth(request.getDateOfBirth() != null ? request.getDateOfBirth().toLocalDate() : null)
                .status(request.getStatus())
                .partnerId(partnerId)
                .parentId(actualParentId)
                .descriptionJson(descriptionJson)
                .build();
        
        return studentRepository.save(student);
    }

    @Override
    public GenerateFormData getGenerateFormData(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Partner not found."));
        
        Integer centerId = partner.getCenter() != null ? partner.getCenter().getId() : null;
        
        // C# filters by centerId if present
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
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new IllegalArgumentException("Partner not found."));

        String[] parts = request.getUserId().split("-");
        String type = parts[0];
        Integer actualId = Integer.parseInt(parts[1]);

        String key = generateUniqueKey();
        
        MoovPassKey passKey = MoovPassKey.builder()
                .partnerId(partnerId)
                .centerId(partner.getCenter() != null ? partner.getCenter().getId() : null)
                .classId(request.getPassCategory() == 2 ? request.getClassId().intValue() : null)
                .studentId(type.equals("stu") ? actualId : null)
                .parentId(type.equals("par") ? actualId : null)
                .passCategory(request.getPassCategory())
                .passType(request.getPassCategory() == 1 ? 1 : 2)
                .remainingSessions(request.getQuantity())
                .keyCode(key)
                .generatedAt(LocalDateTime.now())
                .build();
        
        // Note: C# generates QR here using QRCodeService (skipping for now unless requested)
        moovPassKeyRepository.save(passKey);
        
        return key;
    }

    @Override
    public List<RegistrationRequestDetail> listRegistrationRequests(Integer partnerId) {
        List<RegistrationRequest> requests = registrationRepository.findByPartnerId(partnerId);
        return requests.stream().map(this::mapToDetail).collect(Collectors.toList());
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
        // Basic exists check like C#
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
                r.getStatus().name(),
                r.getNote()
        );
    }

    private String generateUniqueKey() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }
}
