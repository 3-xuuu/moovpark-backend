package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TeacherRequest;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TeacherService {

    TeacherRequest applyToPartner(Integer teacherId, Integer partnerId);

    void acceptInvitation(Integer invitationId, Integer teacherId, Integer partnerId);

    void rejectInvitation(Integer invitationId, Integer teacherId, Integer partnerId);

    List<TeacherRequest> getInvitations(Integer teacherId);
    List<TeacherRequest> getApplications(Integer teacherId);

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    Optional<Teacher> findWithCertificatesByUserId(Integer userId);

    void resetPasswordByEmail(String email);

    Teacher updateBasicInfo(Integer teacherId, String degree, boolean isActive,
                           String fullName, java.time.LocalDate dateOfBirth,
                           String gender, String phoneNumber, String address);

    /**
     * [APP] Lấy danh sách distinct Teacher đang dạy các con của 1 Parent trong khoảng ngày.
     *
     * <p>WHY derive từ ClassSchedule thay vì truy vấn Teacher-Parent trực tiếp:
     * Quan hệ Parent↔Teacher không tồn tại ở mức DB (không có bảng trung gian).
     * Teacher "của parent" được hiểu là teacher có schedule trên lớp mà con parent
     * đang theo học. Lấy từ schedule + distinct → hợp nhất đúng business logic.</p>
     */
    List<Teacher> findTeachersForParent(Integer parentId, Integer partnerId,
                                        LocalDate fromDate, LocalDate toDate);

    /**
     * [APP - Teacher] Update toàn bộ profile + avatar + certificates (multipart).
     *
     * <p>WHY 1 endpoint thay vì tách 3: mobile app cần atomic update (nếu
     * save cert fail, rollback cả update profile). Dùng {@code @Transactional}
     * trong impl để đảm bảo transactional scope.</p>
     *
     * @param teacherJson JSON string chứa basic info + certificates list
     *   (mỗi cert có id, fileUrl, title, expiryDate; id=0 = cert mới).
     * @param avatar file avatar mới (optional)
     * @param newCertFiles các file cert mới, thứ tự tương ứng với các cert có id=0 trong teacherJson
     */
    Teacher updateWithCertificates(Integer teacherId, String teacherJson,
                                   MultipartFile avatar,
                                   List<MultipartFile> newCertFiles);
}
