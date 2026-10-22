package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.EnrollmentEventRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Nơi DUY NHẤT ghi trạng thái ghi danh (docs/VONG_DOI_HOC_VIEN_PLAN.md N1b).
 *
 * <p>WHY gom về một chỗ: trước đây ba nơi tự lật cờ {@code is_withdrawn} (xác nhận thanh toán, huỷ đơn, màn học viên),
 * mỗi nơi một kiểu — một nơi quên khoá thẻ, một nơi bỏ rút cả lớp có đơn đã huỷ. Giờ mọi chuyển trạng thái đi qua
 * đây: đổi {@code student_classes.status}, ghi {@link EnrollmentEvent}, và giữ trạng thái học viên khớp.</p>
 *
 * <p>Trạng thái học viên TỰ SUY từ ghi danh (luật 7, {@link #refreshStudentStatus}) mỗi khi ghi danh đổi: còn lớp đang học
 * → "đang học"; không còn nhưng có lớp bảo lưu → "bảo lưu"; không còn và có lớp hoàn thành → "đã học xong"; còn lại →
 * "đã nghỉ". Trước đây chỉ tự đổi một hướng (vào lớp → đang học) vì cổng đăng nhập app phụ huynh chặn con "đã nghỉ"; từ khi
 * cổng mở cho phụ huynh có kết quả, đề nghị tái tục, bảo lưu hoặc tín dụng ví (L5), việc tự suy không còn khoá phụ huynh
 * đúng lúc họ cần xem kết quả huỷ. Nút sửa tay trạng thái ở màn học viên vẫn còn làm lối thoát cho dữ liệu nhập từ ngoài.</p>
 *
 * <p>Các method chạy trong transaction của caller (REQUIRED) để nhật ký, dòng ghi danh và việc của caller (hoá đơn,
 * huỷ thẻ, đảo doanh thu) cùng commit hoặc cùng rollback.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EnrollmentService {

    private final StudentClassRepository studentClassRepository;
    private final EnrollmentEventRepository eventRepository;
    private final StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;

    /**
     * Đưa học viên vào lớp: tạo dòng mới, hoặc mở lại dòng đã rút. Idempotent — đang học rồi thì không làm gì.
     *
     * @return true nếu có thay đổi (tạo mới hoặc mở lại)
     */
    @Transactional
    public boolean enroll(int studentId, int classId, Integer registrationRequestId, Integer actorUserId) {
        StudentClass existing = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if(existing==null || existing.getStatus()!=EnrollmentStatus.ACTIVE) assertAccepting(classId);
        if (existing == null) {
            StudentClass created = studentClassRepository.save(StudentClass.builder()
                    .studentId(studentId)
                    .classId(classId)
                    .registrationDate(LocalDateTime.now())
                    .registrationRequestId(registrationRequestId)
                    .build());
            record(created, EnrollmentEvent.ENROLLED, null, null, actorUserId);
        } else if (existing.getStatus() != EnrollmentStatus.ACTIVE) {
            EnrollmentStatus from = existing.getStatus();
            existing.reactivate(registrationRequestId);
            studentClassRepository.save(existing);
            record(existing, EnrollmentEvent.RE_ENROLLED, from, null, actorUserId);
        } else {
            return false;
        }
        markStudentStudying(studentId);
        return true;
    }

    /**
     * Rút học viên khỏi lớp. Không có dòng ghi danh hoặc đã rút rồi thì không làm gì.
     *
     * @return true nếu vừa chuyển sang đã rút
     */
    @Transactional
    public boolean withdraw(int studentId, int classId, String reason, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() == EnrollmentStatus.WITHDRAWN) return false;
        EnrollmentStatus from = sc.getStatus();
        sc.withdraw(reason);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.WITHDRAWN, from, reason, actorUserId);
        refreshStudentStatus(studentId);
        return true;
    }

    /**
     * Bảo lưu học viên đang học. Học viên không còn lớp nào đang học thì thành "bảo lưu".
     *
     * @return true nếu vừa chuyển sang bảo lưu
     */
    @Transactional
    public boolean freeze(int studentId, int classId, java.time.LocalDate until, String reason, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() != EnrollmentStatus.ACTIVE) return false;
        if(classRepository.findById(classId).map(c -> c.isCancellationPending()).orElse(false)) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CLASS_CANCELLATION_PENDING",
                    "Finish class cancellation before changing enrollment hold status.");
        }
        EnrollmentStatus from = sc.getStatus();
        sc.freeze(until, reason);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.FROZEN, from, reason, actorUserId);
        refreshStudentStatus(studentId);
        return true;
    }

    /**
     * Quay lại lớp sau bảo lưu. Caller PHẢI kiểm còn chỗ trước (bảo lưu đã nhả chỗ).
     *
     * @return true nếu vừa mở lại
     */
    @Transactional
    public boolean unfreeze(int studentId, int classId, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() != EnrollmentStatus.FROZEN) return false;
        assertAccepting(classId);
        EnrollmentStatus from = sc.getStatus();
        sc.reactivate(null);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.UNFROZEN, from, null, actorUserId);
        refreshStudentStatus(studentId);
        return true;
    }

    private void assertAccepting(Integer classId) {
        var clazz=classRepository.findById(classId).orElseThrow(() ->
                new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Class not found."));
        if(!clazz.isAcceptingEnrollments()) throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                "CLASS_NOT_ACCEPTING_ENROLLMENTS","This class is closed or being cancelled and does not accept enrollments.");
    }

    /**
     * Rút khỏi lớp cũ vì chuyển sang lớp khác: cùng việc với {@link #withdraw} nhưng ghi sự kiện TRANSFERRED để lịch sử
     * phân biệt "nghỉ" với "chuyển".
     */
    @Transactional
    public boolean transferOut(int studentId, int classId, String reason, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() == EnrollmentStatus.WITHDRAWN) return false;
        EnrollmentStatus from = sc.getStatus();
        sc.withdraw(reason);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.TRANSFERRED, from, reason, actorUserId);
        refreshStudentStatus(studentId);
        return true;
    }

    /**
     * Hoàn tác một lần rút nhầm (màn học viên). Khác {@link #enroll} ở nhật ký: ghi RESTORED để phân biệt với việc
     * đăng ký lại và trả tiền.
     *
     * @return true nếu vừa mở lại
     */
    @Transactional
    public boolean restore(int studentId, int classId, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() == EnrollmentStatus.ACTIVE) return false;
        EnrollmentStatus from = sc.getStatus();
        sc.reactivate(null);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.RESTORED, from, null, actorUserId);
        markStudentStudying(studentId);
        return true;
    }

    /**
     * Đặt lại trạng thái học viên theo các ghi danh của họ (luật 7). Học viên chưa có ghi danh nào ("chờ ghi danh", dữ liệu
     * nhập từ ngoài) giữ nguyên. Gọi lại khi kết quả cuối khoá được chốt vì lớp đã xong vẫn là ghi danh {@code ACTIVE}.
     */
    @Transactional
    public void refreshStudentStatus(int studentId) {
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null) return;
        List<StudentClass> enrollments = studentClassRepository.findByStudentId(studentId);
        if (enrollments.isEmpty()) return;
        String target = deriveStatus(enrollments);
        if (target.equals(student.getStatus())) return;
        student.setStatus(target);
        studentRepository.save(student);
    }

    /**
     * Ghi danh còn "sống" = đang học và chưa có kết quả cuối khoá. Có ghi danh sống → đang học; không có mà có bảo lưu → bảo lưu;
     * không có mà có lớp hoàn thành → đã học xong; còn lại → đã nghỉ.
     */
    static String deriveStatus(List<StudentClass> enrollments) {
        boolean live = false, frozen = false, completed = false;
        for (StudentClass sc : enrollments) {
            if (sc.getCompletionResult() == CompletionResult.COMPLETED) completed = true;
            if (sc.getStatus() == EnrollmentStatus.FROZEN) frozen = true;
            else if (sc.getStatus() == EnrollmentStatus.ACTIVE && sc.getCompletionResult() == null) live = true;
        }
        if (live) return StudentStatus.CURRENTLY_STUDYING;
        if (frozen) return StudentStatus.TEMPORARILY_SUSPENDED;
        return completed ? StudentStatus.FINISH : StudentStatus.NO_LONGER_STUDYING;
    }

    private void record(StudentClass sc, String type, EnrollmentStatus from, String reason, Integer actorUserId) {
        eventRepository.save(EnrollmentEvent.builder()
                .studentId(sc.getStudentId())
                .classId(sc.getClassId())
                .eventType(type)
                .fromStatus(from)
                .toStatus(sc.getStatus())
                .reason(reason)
                .actorUserId(actorUserId)
                .registrationRequestId(sc.getRegistrationRequestId())
                .build());
    }

    /**
     * Đã trả tiền vào lớp thì không thể còn là "đã học xong / đã nghỉ / bảo lưu". Không kiểm quota ở đây: quota kiểm
     * lúc DUYỆT đơn (trước khi nhận tiền); từ chối lúc này chỉ tạo ra khoản tiền mồ côi.
     */
    private void markStudentStudying(int studentId) {
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null || StudentStatus.CURRENTLY_STUDYING.equals(student.getStatus())) return;
        student.setStatus(StudentStatus.CURRENTLY_STUDYING);
        studentRepository.save(student);
    }
}
