package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;

import java.util.List;

public interface AssignmentService {

    List<AssignmentSummary> getAssignments(Integer partnerId);

    AssignmentDetail getAssignment(Integer id);

    void deleteAssignment(Integer id);
}
