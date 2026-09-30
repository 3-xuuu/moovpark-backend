package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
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
    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;
    private final OperatingUnitService operatingUnitService;

    /**
     * @return {@code null} nếu caller không phải teacher (giữ path cũ); ngược lại
     *         tập partnerId teacher được xem ({root} ∪ zone-assigned). Luôn chứa
     *         root khi resolve được → không bao giờ rỗng trong thực tế.
     */
    public List<Integer> resolveVisiblePartnerIds(User user, Integer fallbackPartnerId) {
        if (user == null) return null;
        Teacher teacher = teacherRepository.findByUserId(user.getId()).orElse(null);
        if (teacher == null) {
            var context = callerContextService.resolve(user);
            if (fallbackPartnerId != null && !callerContextService.ownsNode(context, fallbackPartnerId)) {
                throw new ForbiddenException("Academic data is outside your tenant scope.");
            }
            Integer nodeId = fallbackPartnerId != null ? fallbackPartnerId : context.partnerId();
            List<Integer> ids = new ArrayList<>();
            ids.add(nodeId);
            if (nodeId.equals(context.partnerId()) && context.isRootNode()) {
                ids.addAll(partnerRepository.findByParentId(nodeId).stream().map(p -> p.getId()).toList());
            }
            return ids;
        }

        Integer root = teacher.getRootTenantId() != null ? teacher.getRootTenantId() : fallbackPartnerId;
        List<Integer> ids = new ArrayList<>();
        if (root != null) ids.add(root);
        ids.addAll(assignmentRepository.findActiveZoneIds(teacher.getId(), AssignmentStatus.ACTIVE));
        return ids;
    }

    public Integer resolveWritablePartnerId(User user, Integer requestedPartnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, requestedPartnerId)) {
            throw new ForbiddenException("Academic write target is outside your tenant scope.");
        }
        Integer target = requestedPartnerId != null ? requestedPartnerId : context.partnerId();
        // P4.3 (§11.3 luật 3): chương trình/khoá học của đơn vị đối tác — root chỉ xem.
        //   WHY persona chứ không phải isRootNode(): ngữ cảnh GIÁO VIÊN cũng mang isRootNode=true
        //   (partnerId = root), mà giáo viên của đơn vị đối tác phải soạn được bài của chính họ.
        operatingUnitService.assertRootMayOperate(context.isRootOwner() || context.persona() == CallerContext.Persona.ROOT_STAFF, target);
        return target;
    }
}
