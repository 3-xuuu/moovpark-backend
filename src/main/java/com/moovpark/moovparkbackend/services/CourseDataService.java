package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.*;
import com.moovpark.moovparkbackend.dto.response.CourseDataResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CourseDataService {

    List<CourseDataResponse> getCourseDataList(Integer partnerId);

    CourseDataResponse getCourseData(Integer id, Integer partnerId);

    CourseDataResponse createCourseData(CreateCourseDataRequest request, MultipartFile image, List<MultipartFile> gallery, Integer partnerId);

    CourseDataResponse updateCourseData(Integer id, UpdateCourseDataRequest request, MultipartFile image, List<MultipartFile> gallery, Integer partnerId);

    CourseDataResponse toggleActive(Integer id, Integer partnerId);

    void deleteCourseData(Integer id, Integer partnerId);
}
