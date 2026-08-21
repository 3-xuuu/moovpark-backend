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

    List<StudentResponse.ParentSummary> listParents(StudentAccessContext context);

    /** Typeahead search phu huynh — tra ve top-N khop search (rong = top-N moi nhat). */
    List<StudentResponse.ParentSummary> searchParents(StudentAccessContext context, String search, int limit);

    /** @deprecated Replaced by {@link #pageStudents(StudentAccessContext, String, Pageable)}. */
    @Deprecated
    List<StudentResponse.StudentSummary> listStudents(StudentAccessContext context);

    /**
     * Paginated + searchable student list.
     * @param search optional substring match on fullName/parentName/parentPhone (case-insensitive). Empty = all.
     */
    Page<StudentResponse.StudentSummary> pageStudents(StudentAccessContext context, String search, Pageable pageable);

    StudentResponse.StudentDetail getStudent(Integer studentId, StudentAccessContext context);

    /** @return id học viên vừa tạo — luồng convert lead cần để gán converted_student_id. */
    Integer createStudent(StudentCreateRequest request, StudentAccessContext context);

    void updateStudent(StudentUpdateRequest request, StudentAccessContext context);

    void toggleStatus(Integer studentId, String status, StudentAccessContext context);

    void bulkAssign(BulkAssignRequest request, StudentAccessContext context);

    void withdrawClasses(WithdrawRequest request, StudentAccessContext context);
}
