package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Xuất dữ liệu của một học viên cho phụ huynh (A13-03, quyền được truy cập): hồ sơ, ghi danh, điểm danh (kèm ghi chú), đơn nghỉ,
 * người đón và lịch sử đón về, đồng ý đã cấp, yêu cầu quyền dữ liệu. CCCD không xuất lại (đã ẩn với học viên nhỏ tuổi), ảnh đính kèm
 * chỉ xuất đường dẫn. Chưa gồm: tin nhắn chat, bài nộp, học bạ (xem {@code purgeLearningRecords} về phạm vi tương tự).
 */
@Service
@RequiredArgsConstructor
public class StudentDataExportService {

    private final StudentRepository studentRepository;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String, Object> export(Integer studentId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentId));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", LocalDateTime.now().toString());
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", student.getId());
        profile.put("fullName", student.getFullName());
        profile.put("dateOfBirth", student.getDateOfBirth() == null ? null : student.getDateOfBirth().toString());
        profile.put("gender", student.getGender() == null ? null : student.getGender().name());
        profile.put("status", student.getStatus());
        profile.put("pickupRestrictionNote", student.getPickupRestrictionNote());
        out.put("profile", profile);
        out.put("enrollments", rows("SELECT class_id, status, registration_date, start_date, end_date FROM student_classes WHERE student_id = ? ORDER BY class_id", studentId));
        out.put("attendance", rows("SELECT session_date, status, note, teacher_comment FROM attendances WHERE student_id = ? ORDER BY session_date, id", studentId));
        out.put("leaveRequests", rows("SELECT class_schedule_id, custom_reason, attachment_url, status, created_at FROM leave_requests WHERE student_id = ? ORDER BY id", studentId));
        out.put("pickupPersons", rows("SELECT full_name, relationship, active FROM student_pickup_persons WHERE student_id = ? ORDER BY id", studentId));
        out.put("pickupLog", rows("SELECT picked_up_by_name, relationship, listed, picked_up_at FROM student_pickups WHERE student_id = ? ORDER BY picked_up_at", studentId));
        out.put("dataRequests", rows("SELECT status, reason, created_at, due_at, resolved_at FROM data_deletion_requests WHERE student_id = ? ORDER BY id", studentId));
        if (student.getParentId() != null) {
            out.put("consents", rows("SELECT purpose, granted, source, notice_version, created_at FROM parent_consents WHERE parent_id = ? ORDER BY id", student.getParentId()));
        }
        return out;
    }

    private List<Map<String, Object>> rows(String sql, Object arg) {
        return jdbc.queryForList(sql, arg);
    }
}
