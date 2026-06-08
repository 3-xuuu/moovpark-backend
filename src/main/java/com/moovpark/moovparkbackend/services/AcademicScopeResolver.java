package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * AcademicScopeResolver — giới hạn catalog (program/course) mà TEACHER được xem.
 *
 * <p><b>Bệnh gốc:</b> {@code AcademicProgramRepository.findByPartnerId(X)} =
 * {@code WHERE partnerId = X OR partner.parentId = X}. Khi X = rootTenantId
 * (complex), nó trả MỌI program của complex + TẤT CẢ zone con. Đúng cho admin
 * root, nhưng teacher (sessionCtx.partnerId luôn = rootTenantId) tái dùng query
 * này → thấy program/course của zone KHÔNG được phân công (leak).</p>
 *
 * <p><b>Giải:</b> teacher resolve sang TẬP partnerId chính xác =
 * {@code {rootTenantId} ∪ các zone ACTIVE-assigned} rồi query
 * {@code findByPartnerIdIn} (membership thuần, KHÔNG cascade cha→con).</p>
 *
 * <p><b>Chống IDOR:</b> partnerId param coi là untrusted — root lấy server-side
 * từ {@code teacher.rootTenantId}, không tin query string.</p>
 *
 * <p>Caller KHÔNG phải teacher (admin/staff) → trả {@code null} = giữ NGUYÊN hành
 * vi cũ (controller dùng partnerId param + query cascade). Tách bạch để zone
 * isolation phía admin không đổi.</p>
 */
@Component
@RequiredArgsConstructor
public class AcademicScopeResolver {

    private final TeacherRepository teacherRepository;
    private final TeacherZoneAssignmentRepository assignmentRepository;

    /**
     * @return {@code null} nếu caller không phải teacher (giữ path cũ); ngược lại
     *         tập partnerId teacher được xem ({root} ∪ zone-assigned). Luôn chứa
     *         root khi resolve được → không bao giờ rỗng trong thực tế.
     */
    public List<Integer> resolveVisiblePartnerIds(User user, Integer fallbackPartnerId) {
        if (user == null) return null;
        Teacher teacher = teacherRepository.findByUserId(user.getId()).orElse(null);
        if (teacher == null) return null;

        Integer root = teacher.getRootTenantId() != null ? teacher.getRootTenantId() : fallbackPartnerId;
        List<Integer> ids = new ArrayList<>();
        if (root != null) ids.add(root);
        ids.addAll(assignmentRepository.findActiveZoneIds(teacher.getId(), AssignmentStatus.ACTIVE));
        return ids;
    }
}
