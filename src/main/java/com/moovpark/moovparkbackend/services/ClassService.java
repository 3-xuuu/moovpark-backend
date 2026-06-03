package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ClassService {

    /** @deprecated Replaced by {@link #pageClasses}. */
    @Deprecated
    List<ClassResponse.ClassSummary> listClasses(Integer partnerId);

    Page<ClassResponse.ClassSummary> pageClasses(Integer partnerId, String search, Pageable pageable);

    ClassResponse.ClassDetail getClass(Integer classId, Integer partnerId);

    ClassResponse.ClassSummary createClass(ClassCreateRequest request, Integer partnerId);

    ClassResponse.ClassSummary updateClass(Integer classId, ClassCreateRequest request, Integer partnerId);

    void deleteClass(Integer classId, Integer partnerId);

    /** Đóng lớp — hết kỳ, không nhận HS mới (ẩn khỏi dropdown đăng ký). */
    void closeClass(Integer classId, Integer partnerId);

    /** Mở lại lớp đã đóng. */
    void reopenClass(Integer classId, Integer partnerId);
}
