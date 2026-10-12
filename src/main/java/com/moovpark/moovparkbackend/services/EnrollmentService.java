package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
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

/**
 * Nơi DUY NHẤT ghi trạng thái ghi danh (docs/VONG_DOI_HOC_VIEN_PLAN.md N1b).
 *
 * <p>WHY gom về một chỗ: trước đây ba nơi tự lật cờ {@code is_withdrawn} (xác nhận thanh toán, huỷ đơn, màn học viên),
 * mỗi nơi một kiểu — một nơi quên khoá thẻ, một nơi bỏ rút cả lớp có đơn đã huỷ. Giờ mọi chuyển trạng thái đi qua
 * đây: đổi {@code student_classes.status}, ghi {@link EnrollmentEvent}, và giữ trạng thái học viên khớp.</p>
 *
 * <p>Trạng thái học viên chỉ được đụng ở MỘT hướng, cố ý hẹp: vào lớp → "đang học". Rút lớp KHÔNG tự đổi trạng
 * thái học viên: cổng đăng nhập app phụ huynh chỉ mở cho con "đang học" / "chờ ghi danh", nên tự chuyển sang "đã
 * nghỉ" khi huỷ đơn sẽ khoá phụ huynh khỏi app đúng lúc họ cần xem kết quả huỷ. "Đã nghỉ" / "đã học xong" tự suy
 * chờ quyết định về quyền vào app của phụ huynh cũ (đợt L5) và hoàn thành khoá (đợt L4).</p>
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

    /**
     * Đưa học viên vào lớp: tạo dòng mới, hoặc mở lại dòng đã rút. Idempotent — đang học rồi thì không làm gì.
     *
     * @return true nếu có thay đổi (tạo mới hoặc mở lại)
     */
    @Transactional
    public boolean enroll(int studentId, int classId, Integer registrationRequestId, Integer actorUserId) {
        StudentClass existing = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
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
        return true;
    }

    /**
     * Bảo lưu học viên đang học. Không đổi trạng thái học viên (vẫn còn lớp để quay lại).
     *
     * @return true nếu vừa chuyển sang bảo lưu
     */
    @Transactional
    public boolean freeze(int studentId, int classId, java.time.LocalDate until, String reason, Integer actorUserId) {
        StudentClass sc = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
        if (sc == null || sc.getStatus() != EnrollmentStatus.ACTIVE) return false;
        EnrollmentStatus from = sc.getStatus();
        sc.freeze(until, reason);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.FROZEN, from, reason, actorUserId);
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
        EnrollmentStatus from = sc.getStatus();
        sc.reactivate(null);
        studentClassRepository.save(sc);
        record(sc, EnrollmentEvent.UNFROZEN, from, null, actorUserId);
        return true;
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
