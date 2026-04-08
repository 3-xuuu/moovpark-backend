package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;

import java.util.List;

public interface ClassService {

    List<ClassResponse.ClassSummary> listClasses(Integer partnerId);

    ClassResponse.ClassDetail getClass(Integer classId, Integer partnerId);

    ClassResponse.ClassSummary createClass(ClassCreateRequest request, Integer partnerId);

    ClassResponse.ClassSummary updateClass(Integer classId, ClassCreateRequest request, Integer partnerId);

    void deleteClass(Integer classId, Integer partnerId);
}
