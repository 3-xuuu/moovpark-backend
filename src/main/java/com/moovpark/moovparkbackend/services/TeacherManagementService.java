package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.CreateTeacherRequest;
import com.moovpark.moovparkbackend.dto.request.PublicTeacherApplyRequest;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.InvitableTeacher;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.RequestSummary;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.TeacherDetail;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.TeacherSummary;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.ToggleTeacherStatusResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Partner-side Teacher management.
 * Separate from teacher-side TeacherService (which handles teacher's own profile/applications).
 */
public interface TeacherManagementService {

    // ──── CRUD ────
    /** @deprecated Use {@link #pageTeachers}. */
    @Deprecated
    List<TeacherSummary> listTeachers(Integer partnerId);

    Page<TeacherSummary> pageTeachers(Integer partnerId, String search, Pageable pageable);
    TeacherDetail getTeacher(Integer teacherId, Integer partnerId);
    void createTeacher(CreateTeacherRequest request, MultipartFile avatarFile,
                       MultipartFile[] certificateFiles, String[] certificateTitles, Integer partnerId);
    void updateTeacher(Integer teacherId, com.moovpark.moovparkbackend.dto.request.UpdateTeacherRequest request, MultipartFile avatarFile,
                       MultipartFile[] certificateFiles, String[] certificateTitles, Integer partnerId);
    void deleteCertificate(Integer teacherId, Integer certificateId, Integer partnerId);
    ToggleTeacherStatusResult toggleStatus(Integer teacherId, boolean active, Integer partnerId);
    void toggleShowOnWeb(Integer teacherId, boolean showOnWeb, Integer partnerId);

    // ──── Chi nhánh tự quản giáo viên (docs/ROLE_FUNCTION_MAP.md §11.11, P4.8) ────
    /** Tạo giáo viên vào pool của root và gán luôn vào chi nhánh tạo — cùng một transaction. */
    void createTeacherForBranch(CreateTeacherRequest request, MultipartFile avatarFile,
                                MultipartFile[] certificateFiles, String[] certificateTitles,
                                Integer rootTenantId, Integer branchId, Integer assignedBy);

    /** Chặn (403) nếu giáo viên không nằm trong pool, hoặc còn dạy ở chi nhánh khác ngoài {@code branchId}. */
    void assertManagedByBranch(Integer teacherId, Integer rootTenantId, Integer branchId);

    // ──── Invitations (Premium) ────
    List<InvitableTeacher> listInvitableTeachers(Integer partnerId);
    void sendInvitation(Integer teacherId, Integer partnerId);

    // ──── Applications (Premium) ────
    List<RequestSummary> listApplications(Integer partnerId);
    void approveApplication(Integer requestId, Integer partnerId);
    void rejectApplication(Integer requestId, Integer partnerId);

    // ──── Public / Network Applications ────
    void applyAsTeacher(PublicTeacherApplyRequest request, MultipartFile cvFile);

    // ──── System Admin ────
    List<TeacherSummary> listSystemTeachers(Integer partnerId);
    TeacherDetail getSystemTeacherDetail(Integer teacherId);
}
