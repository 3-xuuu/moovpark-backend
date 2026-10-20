package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Nguồn sự thật DUY NHẤT cho "người gọi là ai, được thấy gì" (ROLE-AUDIT P1-3).
 *
 * <p>Trước đây mỗi controller/service tự viết {@code resolveRootTenantId},
 * {@code scopePartnerId}, {@code resolveScope}… — ~65 hàm ở ~35 file, trong đó vài bản
 * fail-open ({@code .orElse(fallback)}, {@code catch → null}) là gốc của mọi lỗi rò chéo
 * tenant. Lớp này gom về một chỗ, fail-closed: không khớp persona nào → 403.</p>
 *
 * <p>Nguyên tắc: tham số {@code partnerId}/{@code centerId} từ client KHÔNG BAO GIỜ là
 * phạm vi. Nếu client chỉ định một node đích thì đi qua {@link #requireNodeInScope}.</p>
 *
 * <p>Thứ tự nhận diện: SYSTEM_ADMIN (theo role, tường minh) → Staff → Partner → Teacher
 * → Parent. Tài khoản kiêm nhiều hồ sơ lấy hồ sơ đầu tiên khớp — cùng thứ tự với
 * {@code PartnerServiceImpl.findByUserId} cũ để không đổi hành vi của 29 nơi đang gọi.</p>
 */
@Service
@RequiredArgsConstructor
public class CallerContextService {

    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;

    /** Người giám hộ phụ (A9-02); null trong test dựng tay — khi đó chỉ có người giám hộ chính. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GuardianAccessService guardianAccess;

    // ═════════════════════════════ resolve ═════════════════════════════

    /**
     * Fail-closed: không khớp persona nào → {@link ForbiddenException}. Không nhận fallback
     * từ client.
     */
    @Transactional(readOnly = true)
    public CallerContext resolve(User user) {
        if (user == null) {
            throw new ForbiddenException("Sign-in required.");
        }
        if (user.getRoles() != null && user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            return new CallerContext(Persona.SYSTEM_ADMIN, null, null, false, null, null, false,
                    null, null, List.of(), null, null, List.of());
        }

        Staff staff = staffRepository.findByUserId(user.getId()).orElse(null);
        if (staff != null) {
            return tenantContext(nodeOrThrow(staff.getPartnerId()), staff);
        }

        Partner owned = partnerRepository.findByUserId(user.getId()).orElse(null);
        if (owned != null) {
            return tenantContext(owned, null);
        }

        Teacher teacher = teacherRepository.findByUserId(user.getId()).orElse(null);
        if (teacher != null) {
            return teacherContext(teacher);
        }

        Parent parent = parentRepository.findByUserId(user.getId()).orElse(null);
        if (parent != null) {
            return parentContext(parent);
        }

        throw new ForbiddenException("The account is not linked to any profile (center, staff, teacher, parent).");
    }

    private CallerContext tenantContext(Partner node, Staff staff) {
        boolean isRootNode = node.getParentId() == null;
        Integer rootId = isRootNode ? node.getId() : node.getParentId();
        String rootName = isRootNode
                ? node.getName()
                : partnerRepository.findById(rootId).map(Partner::getName).orElse(null);
        List<Integer> branches = isRootNode ? partnerRepository.findIdsByParentId(node.getId()) : List.of();
        boolean isOwner = staff == null;
        Persona persona = isOwner
                ? (isRootNode ? Persona.ROOT_OWNER : Persona.BRANCH_OWNER)
                : (isRootNode ? Persona.ROOT_STAFF : Persona.BRANCH_STAFF);
        return new CallerContext(persona, node.getId(), rootId, isRootNode,
                staff != null ? staff.getId() : null,
                staff != null ? staff.getRole() : null,
                isOwner, node.getName(), rootName, branches, null, null, List.of());
    }

    private CallerContext teacherContext(Teacher teacher) {
        Integer root = teacher.getRootTenantId();
        if (root == null) {
            // Teacher chưa gắn tenant → không có phạm vi. Không đoán từ tham số client.
            throw new ForbiddenException("The teacher does not belong to any center.");
        }
        String rootName = partnerRepository.findById(root).map(Partner::getName).orElse(null);
        List<Integer> zones = teacherZoneAssignmentRepository.findActiveZoneIds(teacher.getId(), AssignmentStatus.ACTIVE);
        return new CallerContext(Persona.TEACHER, root, root, true, null, null, false,
                rootName, rootName, zones, teacher.getId(), null, List.of());
    }

    private CallerContext parentContext(Parent parent) {
        // PARENT không có tenant (quyết định 21/09/2026): chỉ parentId + studentIds.
        List<Integer> studentIds = guardianAccess != null
                ? guardianAccess.viewableStudentIds(parent.getId())
                : studentRepository.findByParentId(parent.getId()).stream().map(Student::getId).toList();
        return new CallerContext(Persona.PARENT, null, null, false, null, null, false,
                null, null, List.of(), null, parent.getId(), studentIds);
    }

    private Partner nodeOrThrow(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    // ═══════════════════════ node / zone (tenant) ═══════════════════════

    /**
     * {@code targetPartnerId} là chính node của caller hoặc một chi nhánh con trực tiếp.
     * {@code null} nghĩa là "node của mình" → true.
     */
    @Transactional(readOnly = true)
    public boolean ownsNode(CallerContext ctx, Integer targetPartnerId) {
        if (targetPartnerId == null || targetPartnerId.equals(ctx.partnerId())) return true;
        return ctx.visibleBranchIds().contains(targetPartnerId);
    }

    /**
     * Node đích client chỉ định phải nằm trong phạm vi caller; {@code null} → node của caller.
     * Thay các hàm {@code assertPartnerInScope} / {@code requirePartnerInScope} trong controller.
     *
     * @return partnerId hiệu lực để truyền xuống service.
     * @throws ForbiddenException ngoài phạm vi, hoặc caller không có tenant (PARENT / SYSTEM_ADMIN).
     */
    @Transactional(readOnly = true)
    public Integer requireNodeInScope(CallerContext ctx, Integer targetPartnerId) {
        if (targetPartnerId == null) return ctx.partnerId();
        if (!ownsNode(ctx, targetPartnerId)) {
            throw new ForbiddenException("Unit " + targetPartnerId + " is outside your scope.");
        }
        return targetPartnerId;
    }

    /**
     * Zone hiệu lực cho dữ liệu neo theo chi nhánh (bảng giá, …) — thay {@code ZoneScopeResolver}.
     * <ul>
     *   <li>Caller ở chi nhánh → luôn chi nhánh mình, bỏ qua {@code explicitZoneId}.</li>
     *   <li>Caller ở root, không chỉ zone → root (đọc cross-zone); ghi thì bắt buộc chỉ zone.</li>
     *   <li>Caller ở root, chỉ zone → zone phải là con trực tiếp.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public Integer requireZone(CallerContext ctx, Integer explicitZoneId, boolean requireForWrite) {
        Integer own = ctx.partnerId();
        if (!ctx.isRootNode()) return own;
        if (explicitZoneId == null) {
            if (requireForWrite) {
                throw new ForbiddenException("Please select a branch before saving this data.");
            }
            return own;
        }
        if (!ctx.visibleBranchIds().contains(explicitZoneId)) {
            throw new ForbiddenException("Branch " + explicitZoneId + " does not belong to your center.");
        }
        return explicitZoneId;
    }

    /**
     * Phạm vi mẫu chứng chỉ / báo cáo — thay {@code TemplateScopeResolver}.
     * PARENT / SYSTEM_ADMIN → 403 (trước đây: fallback theo tham số client — H12 FO-3).
     */
    public TemplateScope templateScope(CallerContext ctx) {
        return switch (ctx.persona()) {
            case ROOT_OWNER -> new TemplateScope(ctx.rootId(), null, false, null);
            case ROOT_STAFF -> new TemplateScope(ctx.rootId(), null, true, null);   // vận hành cả complex
            case BRANCH_OWNER, BRANCH_STAFF -> new TemplateScope(ctx.rootId(), ctx.branchId(), false, null);
            case TEACHER -> new TemplateScope(ctx.rootId(), null, false, ctx.visibleBranchIds());
            case PARENT, SYSTEM_ADMIN -> throw new ForbiddenException(
                    "This account does not belong to any center, so it cannot view certificate / report templates.");
        };
    }

    /**
     * Staff {@code staffId} có nằm trong phạm vi (node của caller + các chi nhánh con) không.
     * {@code null} = gỡ gán → true.
     */
    @Transactional(readOnly = true)
    public boolean staffInScope(CallerContext ctx, Integer staffId) {
        if (staffId == null) return true;
        return staffRepository.findByIdAndRootScopeWithUser(staffId, ctx.partnerId()).isPresent();
    }

    // ═════════════════════════ student / teacher ═════════════════════════

    /**
     * Học viên thuộc phạm vi caller — thay {@code StudentScopeGuard} và các nhánh PARENT/TEACHER
     * rải trong controller.
     * <ul>
     *   <li>PARENT → là con mình (qua {@code Student.parentId}, KHÔNG qua tenant).</li>
     *   <li>TEACHER → đang học lớp giáo viên dạy (chủ nhiệm hoặc có lịch).</li>
     *   <li>Chi nhánh → học viên có lớp trong chi nhánh; root → cùng rootTenantId.</li>
     *   <li>SYSTEM_ADMIN → 403: không có nghiệp vụ nào cần admin hệ thống đọc học viên.</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    /**
     * {@link #requireStudent} cho từng id theo đúng thứ tự (lỗi ở id đầu tiên không hợp lệ).
     * Phụ huynh / giáo viên: nạp trước cả lô học viên 1 câu, findById trong vòng kiểm trúng
     * cache cấp 1 thay vì 1 câu mỗi id.
     */
    public List<Student> requireStudents(CallerContext ctx, List<Integer> studentIds) {
        if (ctx.persona() == Persona.PARENT || ctx.persona() == Persona.TEACHER) {
            studentRepository.findAllById(studentIds.stream().filter(java.util.Objects::nonNull).distinct().toList());
        }
        return studentIds.stream().map(studentId -> requireStudent(ctx, studentId)).toList();
    }

    public Student requireStudent(CallerContext ctx, Integer studentId) {
        if (studentId == null) {
            throw new ForbiddenException("Student is missing.");
        }
        return switch (ctx.persona()) {
            case PARENT -> {
                Student s = studentRepository.findById(studentId).orElse(null);
                boolean primary = s != null && s.getParentId() != null && s.getParentId().equals(ctx.parentId());
                boolean guardian = s != null && !primary && guardianAccess != null
                        && guardianAccess.has(ctx.parentId(), s, GuardianAccessService.Right.VIEW);
                if (!primary && !guardian) {
                    throw new ForbiddenException("Parents can only view their own children's data.");
                }
                yield s;
            }
            case TEACHER -> {
                boolean taught = !studentClassRepository
                        .findActiveStudentIdsTaughtByTeacher(List.of(studentId), ctx.teacherId())
                        .isEmpty();
                if (!taught) {
                    throw new ForbiddenException("Teachers can only view students in the classes they teach.");
                }
                yield studentRepository.findById(studentId)
                        .orElseThrow(() -> new ForbiddenException("The student is outside your scope."));
            }
            case ROOT_OWNER, ROOT_STAFF -> studentRepository.findByIdAndRootTenantId(studentId, ctx.rootId())
                    .orElseThrow(() -> new ForbiddenException("The student does not belong to your center."));
            case BRANCH_OWNER, BRANCH_STAFF -> studentRepository.findByIdInZoneScope(studentId, ctx.branchId())
                    .orElseThrow(() -> new ForbiddenException("The student does not belong to your branch."));
            case SYSTEM_ADMIN -> throw new ForbiddenException("System administrators cannot access student records.");
        };
    }

    /**
     * TEACHER chỉ được là chính mình ({@code requestedTeacherId} null hoặc = mình).
     * Persona tenant → giáo viên phải thuộc cùng root. PARENT / SYSTEM_ADMIN → 403.
     *
     * @return teacherId hiệu lực.
     */
    @Transactional(readOnly = true)
    public Integer requireTeacher(CallerContext ctx, Integer requestedTeacherId) {
        if (ctx.isTeacher()) {
            if (requestedTeacherId != null && !requestedTeacherId.equals(ctx.teacherId())) {
                throw new ForbiddenException("Teachers can only act on their own behalf.");
            }
            return ctx.teacherId();
        }
        if (!ctx.persona().isTenant()) {
            throw new ForbiddenException("This account does not manage teachers.");
        }
        if (requestedTeacherId == null) {
            throw new ForbiddenException("Teacher is missing.");
        }
        Teacher t = teacherRepository.findById(requestedTeacherId).orElse(null);
        if (t == null || t.getRootTenantId() == null || !t.getRootTenantId().equals(ctx.rootId())) {
            throw new ForbiddenException("The teacher does not belong to your center.");
        }
        return t.getId();
    }

    // ═══════════════════════════════ parent ═══════════════════════════════

    /**
     * Caller phải là PARENT, và nếu client gửi {@code requestedParentId} thì phải là chính mình.
     * Kế thừa {@code AppIdentityGuard.requireParent}.
     */
    public Integer requireParent(CallerContext ctx, Integer requestedParentId) {
        if (!ctx.isParent()) {
            throw new ForbiddenException("Only parents may access this resource.");
        }
        if (requestedParentId != null && !requestedParentId.equals(ctx.parentId())) {
            throw new ForbiddenException("Parents may only access their own data.");
        }
        return ctx.parentId();
    }

    /**
     * Root tenant của các con — CHỈ cho màn danh sách (thông báo, lịch…) của phụ huynh, tính lại
     * mỗi lần gọi, không lưu trong context. KHÔNG dùng để kiểm tra quyền trên một bản ghi cụ thể:
     * việc đó luôn đi qua {@link #requireStudent}. Phụ huynh có con ở nhiều trung tâm → nhiều root.
     */
    @Transactional(readOnly = true)
    public List<Integer> tenantsOfChildren(CallerContext ctx) {
        requireParent(ctx, null);
        if (ctx.studentIds().isEmpty()) return List.of();
        return studentRepository.findAllById(ctx.studentIds()).stream()
                .map(Student::getRootTenantId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
    }

    /** {@code studentId} là con của caller (PARENT). Kế thừa {@code AppIdentityGuard.requireChild}. */
    @Transactional(readOnly = true)
    public Student requireChild(CallerContext ctx, Integer studentId) {
        requireParent(ctx, null);
        return requireStudent(ctx, studentId);
    }
}
