package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.OutputGuarantee;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OutputGuaranteeRepository extends JpaRepository<OutputGuarantee, Integer> {

    Optional<OutputGuarantee> findByStudentIdAndClassId(Integer studentId, Integer classId);

    List<OutputGuarantee> findByRootTenantIdOrderByResultDeadlineAsc(Integer rootTenantId);

    List<OutputGuarantee> findByClassIdOrderByIdAsc(Integer classId);

    List<OutputGuarantee> findByStudentIdInOrderByResultDeadlineAsc(Collection<Integer> studentIds);

    /** Cam kết còn chờ kết quả đã quá hạn nộp (TRACKING) hoặc quyền học lại đã quá hạn dùng (RETAKE_GRANTED). */
    List<OutputGuarantee> findByStatusAndResultDeadlineBefore(GuaranteeStatus status, LocalDate before);

    List<OutputGuarantee> findByStatusAndRetakeValidUntilBefore(GuaranteeStatus status, LocalDate before);

    /** Cam kết còn chờ kết quả sắp hết hạn nộp mà chưa nhắc. */
    List<OutputGuarantee> findByStatusAndResultDeadlineBetweenAndDeadlineRemindedAtIsNull(
            GuaranteeStatus status, LocalDate from, LocalDate to);
}
