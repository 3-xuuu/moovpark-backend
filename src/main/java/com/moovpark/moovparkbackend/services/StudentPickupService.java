package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.PickupRequests.PersonRequest;
import com.moovpark.moovparkbackend.dto.request.PickupRequests.RecordRequest;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.PersonDto;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.PickupDto;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.RecordResult;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.StatusDto;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentPickup;
import com.moovpark.moovparkbackend.models.StudentPickupPerson;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.StudentPickupPersonRepository;
import com.moovpark.moovparkbackend.repositories.StudentPickupRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Người được đón và ghi nhận đón về (audit A9-01, bản tối thiểu). Service KHÔNG tự kiểm quyền truy cập học viên —
 * controller của từng audience (phụ huynh, giáo viên, nhân viên) kiểm trước khi gọi.
 *
 * <p>Ghi nhận đón về không bao giờ bị chặn: bé đang đứng ở cổng và người đón có thể đúng là người thân chưa kịp vào danh
 * sách. Thay vào đó người ngoài danh sách bị ghi rõ {@code listed=false}, bắt buộc có lý do, và phụ huynh nhận cảnh báo
 * riêng ngay lập tức.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StudentPickupService {

    static final int DEFAULT_LIST_REQUIRED_UNDER_AGE = 10;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final StudentPickupPersonRepository personRepository;
    private final StudentPickupRepository pickupRepository;
    private final StudentRepository studentRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final AcademicPolicyService academicPolicies;
    private final EnrollmentNotifier notifier;
    private final TenantClock clock;

    @Transactional(readOnly = true)
    public StatusDto status(Integer studentId) {
        Student student = student(studentId);
        List<PersonDto> persons = personRepository.findByStudentIdAndActiveTrueOrderByIdAsc(studentId).stream()
                .map(StudentPickupService::dto).toList();
        boolean required = listRequired(student);
        return new StatusDto(studentId, persons, student.getPickupRestrictionNote(), required, required && persons.isEmpty());
    }

    @Transactional
    public PersonDto addPerson(Integer studentId, PersonRequest request, Integer actorUserId) {
        student(studentId);
        return dto(personRepository.save(StudentPickupPerson.builder()
                .studentId(studentId)
                .fullName(request.fullName().strip())
                .relationship(request.relationship().strip())
                .phone(blankToNull(request.phone()))
                .photoUrl(blankToNull(request.photoUrl()))
                .createdByUserId(actorUserId)
                .build()));
    }

    @Transactional
    public PersonDto updatePerson(Integer studentId, Integer personId, PersonRequest request) {
        StudentPickupPerson person = activePerson(studentId, personId);
        person.setFullName(request.fullName().strip());
        person.setRelationship(request.relationship().strip());
        person.setPhone(blankToNull(request.phone()));
        person.setPhotoUrl(blankToNull(request.photoUrl()));
        return dto(personRepository.save(person));
    }

    /** Bỏ khỏi danh sách; các lần đón cũ vẫn giữ tên đã chụp. */
    @Transactional
    public void removePerson(Integer studentId, Integer personId) {
        StudentPickupPerson person = activePerson(studentId, personId);
        person.setActive(false);
        personRepository.save(person);
    }

    @Transactional
    public StatusDto setRestriction(Integer studentId, String note) {
        Student student = student(studentId);
        student.setPickupRestrictionNote(blankToNull(note));
        studentRepository.save(student);
        return status(studentId);
    }

    @Transactional(readOnly = true)
    public List<PickupDto> history(Integer studentId) {
        student(studentId);
        return pickupRepository.findTop50ByStudentIdOrderByPickedUpAtDescIdDesc(studentId).stream()
                .map(StudentPickupService::dto).toList();
    }

    @Transactional
    public RecordResult record(RecordRequest request, Integer actorUserId) {
        Student student = student(request.studentId());
        StudentPickupPerson person = request.personId() == null ? null : activePerson(student.getId(), request.personId());
        String name = person != null ? person.getFullName() : blankToNull(request.pickedUpByName());
        if (name == null) {
            throw new BusinessException("PICKUP_NAME_REQUIRED", "Enter who picked the child up.");
        }
        if (person == null && blankToNull(request.note()) == null) {
            throw new BusinessException("PICKUP_UNLISTED_REASON_REQUIRED",
                    "This person is not on the pickup list. Write why the child was released to them.");
        }
        ClassSchedule schedule = request.scheduleId() == null ? null
                : scheduleRepository.findById(request.scheduleId())
                        .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        Integer classId = schedule != null ? schedule.getClassId() : request.classId();
        String relationship = person != null ? person.getRelationship() : blankToNull(request.relationship());

        StudentPickup pickup = pickupRepository.save(StudentPickup.builder()
                .studentId(student.getId())
                .classId(classId)
                .classScheduleId(schedule == null ? null : schedule.getId())
                .personId(person == null ? null : person.getId())
                .pickedUpByName(name)
                .relationship(relationship)
                .listed(person != null)
                .note(blankToNull(request.note()))
                .recordedByUserId(actorUserId)
                .pickedUpAt(LocalDateTime.now())
                .build());

        Integer rootId = student.getRootTenantId();
        String time = clock.now(rootId).format(TIME);
        boolean listed = person != null;
        notifier.toParentOf(student.getId(), rootId,
                listed ? ParentNotificationI18n.Key.PICKUP_RECORDED_TITLE : ParentNotificationI18n.Key.PICKUP_UNLISTED_TITLE,
                listed ? ParentNotificationI18n.Key.PICKUP_RECORDED_BODY : ParentNotificationI18n.Key.PICKUP_UNLISTED_BODY,
                student.getFullName() == null ? "" : student.getFullName(), name,
                relationship == null ? "-" : relationship, time);
        if (!listed) {
            log.warn("Unlisted pickup: student={}, name={}, recordedBy={}", student.getId(), name, actorUserId);
        }
        boolean required = listRequired(student);
        boolean missing = required && personRepository.findByStudentIdAndActiveTrueOrderByIdAsc(student.getId()).isEmpty();
        return new RecordResult(dto(pickup), student.getPickupRestrictionNote(), required, missing);
    }

    /** Q24: bắt buộc có danh sách với học viên dưới {@code safety.pickupListRequiredUnderAge} tuổi (mặc định 10). Chưa biết tuổi = không bắt buộc. */
    private boolean listRequired(Student student) {
        if (student.getDateOfBirth() == null) return false;
        int under = academicPolicies.intValue(student.getRootTenantId(), null, null, "safety",
                "pickupListRequiredUnderAge", DEFAULT_LIST_REQUIRED_UNDER_AGE);
        return Period.between(student.getDateOfBirth(), LocalDate.now()).getYears() < under;
    }

    private Student student(Integer studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
    }

    private StudentPickupPerson activePerson(Integer studentId, Integer personId) {
        return personRepository.findByIdAndStudentId(personId, studentId)
                .filter(StudentPickupPerson::isActive)
                .orElseThrow(() -> new BusinessException("PICKUP_PERSON_INVALID",
                        "This person is not on the child's active pickup list."));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static PersonDto dto(StudentPickupPerson p) {
        return new PersonDto(p.getId(), p.getFullName(), p.getRelationship(), p.getPhone(), p.getPhotoUrl());
    }

    private static PickupDto dto(StudentPickup p) {
        return new PickupDto(p.getId(), p.getStudentId(), p.getClassId(), p.getClassScheduleId(), p.getPersonId(),
                p.getPickedUpByName(), p.getRelationship(), p.isListed(), p.getNote(), p.getPickedUpAt());
    }
}
