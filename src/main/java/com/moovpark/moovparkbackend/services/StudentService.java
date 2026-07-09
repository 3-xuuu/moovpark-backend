package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface StudentService {

    List<StudentResponse.ParentSummary> listParents(Integer partnerId);

    /** Typeahead search phu huynh — tra ve top-N khop search (rong = top-N moi nhat). */
    List<StudentResponse.ParentSummary> searchParents(Integer partnerId, String search, int limit);

    /** @deprecated Replaced by {@link #pageStudents(Integer, String, Pageable)}. */
    @Deprecated
    List<StudentResponse.StudentSummary> listStudents(Integer partnerId);

    /**
     * Paginated + searchable student list.
     * @param search optional substring match on fullName/parentName/parentPhone (case-insensitive). Empty = all.
     */
    Page<StudentResponse.StudentSummary> pageStudents(Integer partnerId, String search, Pageable pageable);

    StudentResponse.StudentDetail getStudent(Integer studentId, Integer partnerId);

    /** @return id học viên vừa tạo — luồng convert lead cần để gán converted_student_id. */
    Integer createStudent(StudentCreateRequest request, Integer partnerId);

    void updateStudent(StudentUpdateRequest request, Integer partnerId);

    void toggleStatus(Integer studentId, String status, Integer partnerId);

    void bulkAssign(BulkAssignRequest request, Integer partnerId);

    void withdrawClasses(WithdrawRequest request, Integer partnerId);
}
