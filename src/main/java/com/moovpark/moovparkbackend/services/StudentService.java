package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;

import java.util.List;

public interface StudentService {

    List<StudentResponse.ParentSummary> listParents(Integer partnerId);

    List<StudentResponse.StudentSummary> listStudents(Integer partnerId);

    StudentResponse.StudentDetail getStudent(Integer studentId, Integer partnerId);

    void createStudent(StudentCreateRequest request, Integer partnerId);

    void updateStudent(StudentUpdateRequest request, Integer partnerId);

    void toggleStatus(Integer studentId, String status, Integer partnerId);

    void bulkAssign(BulkAssignRequest request, Integer partnerId);

    void withdrawClasses(WithdrawRequest request, Integer partnerId);
}
