package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.CreateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.UpdateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryAdminView;
import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryView;

import java.util.List;

public interface JobCategoryService {

    /** Public — chỉ category active, tên đã resolve theo lang. */
    List<JobCategoryView> listActive(String lang, String groupCode);

    /** Admin — kể cả inactive, giữ nguyên name_i18n để sửa. */
    List<JobCategoryAdminView> listAllForAdmin();

    JobCategoryAdminView create(CreateJobCategoryRequest request);

    JobCategoryAdminView update(Integer id, UpdateJobCategoryRequest request);
}
