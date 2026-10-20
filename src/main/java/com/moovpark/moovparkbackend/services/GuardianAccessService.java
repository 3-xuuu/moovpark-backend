package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGuardian;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentGuardianRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.PhoneBlindIndex;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Quyền của người giám hộ đối với học viên (A9-02 / C5).
 *
 * <p>Người giám hộ CHÍNH là {@code Student.parentId} và có đủ quyền. Người giám hộ PHỤ là dòng {@link StudentGuardian} với tài khoản
 * phụ huynh riêng: mặc định xem + nhận thông báo (Q25), đóng tiền và đón do người chính hoặc nhân viên cấp; {@code restricted} (hạn chế
 * pháp lý) tắt tất cả. Mọi nơi cần hỏi "phụ huynh này làm được việc X cho học viên này không" đi qua đây thay vì so
 * {@code student.getParentId()}.</p>
 */
@Service
@RequiredArgsConstructor
public class GuardianAccessService {

    public enum Right { VIEW, NOTICES, PAY, PICKUP }

    /** Quyền một người giám hộ phụ được cấp khi thêm / sửa. */
    public record Grant(String relationship, Boolean canView, Boolean canReceiveNotices, Boolean canPay, Boolean canPickup,
                        Boolean restricted, String restrictionNote) {}

    private final StudentGuardianRepository guardianRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;

    @Transactional(readOnly = true)
    public boolean has(Integer parentId, Student student, Right right) {
        if (parentId == null || student == null) return false;
        if (parentId.equals(student.getParentId())) return true;
        return guardianRepository.findByStudentIdAndParentId(student.getId(), parentId)
                .map(g -> allows(g, right)).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean has(Integer parentId, Integer studentId, Right right) {
        return studentRepository.findById(studentId).map(s -> has(parentId, s, right)).orElse(false);
    }

    private static boolean allows(StudentGuardian g, Right right) {
        if (g.isRestricted()) return false;
        return switch (right) {
            case VIEW -> g.isCanView();
            case NOTICES -> g.isCanReceiveNotices();
            case PAY -> g.isCanView() && g.isCanPay();
            case PICKUP -> g.isCanView() && g.isCanPickup();
        };
    }

    /** Học viên một tài khoản phụ huynh được xem: con của chính mình + con của người khác mà mình là người giám hộ phụ được xem. */
    @Transactional(readOnly = true)
    public List<Integer> viewableStudentIds(Integer parentId) {
        Set<Integer> ids = new LinkedHashSet<>();
        studentRepository.findByParentId(parentId).forEach(s -> ids.add(s.getId()));
        guardianRepository.findByParentId(parentId).stream()
                .filter(g -> allows(g, Right.VIEW)).forEach(g -> ids.add(g.getStudentId()));
        return new ArrayList<>(ids);
    }

    /** Học viên một tài khoản được đóng tiền thay: con của chính mình + con mà mình có quyền đóng tiền. */
    @Transactional(readOnly = true)
    public List<Integer> payableStudentIds(Integer parentId) {
        Set<Integer> ids = new LinkedHashSet<>();
        studentRepository.findByParentId(parentId).forEach(s -> ids.add(s.getId()));
        guardianRepository.findByParentId(parentId).stream()
                .filter(g -> allows(g, Right.PAY)).forEach(g -> ids.add(g.getStudentId()));
        return new ArrayList<>(ids);
    }

    /** Parent id sẽ nhận thông báo về học viên: người chính + người giám hộ phụ được nhận tin. */
    @Transactional(readOnly = true)
    public List<Integer> noticeRecipientParentIds(Student student) {
        Set<Integer> ids = new LinkedHashSet<>();
        if (student.getParentId() != null) ids.add(student.getParentId());
        guardianRepository.findByStudentIdOrderByIdAsc(student.getId()).stream()
                .filter(g -> allows(g, Right.NOTICES)).forEach(g -> ids.add(g.getParentId()));
        return new ArrayList<>(ids);
    }

    @Transactional(readOnly = true)
    public List<StudentGuardian> list(Integer studentId) {
        return guardianRepository.findByStudentIdOrderByIdAsc(studentId);
    }

    /**
     * Thêm người giám hộ phụ bằng SĐT hoặc email đã có tài khoản phụ huynh trong cùng trung tâm. Người chưa kích hoạt app thì chưa thêm
     * được — họ cần kích hoạt trước (tìm theo SĐT/email của chính tài khoản đó).
     */
    @Transactional
    public StudentGuardian add(Integer studentId, String phone, String email, Grant grant, Integer actorUserId) {
        Student student = studentRepository.findById(studentId).orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        Parent parent = findParent(student, phone, email);
        if (parent.getId().equals(student.getParentId())) {
            throw new BusinessException("GUARDIAN_IS_PRIMARY", "This person is already the primary guardian.");
        }
        if (grant.relationship() == null || grant.relationship().isBlank()) {
            throw new BusinessException("GUARDIAN_RELATIONSHIP_REQUIRED", "Relationship is required.");
        }
        if (guardianRepository.findByStudentIdAndParentId(studentId, parent.getId()).isPresent()) {
            throw new BusinessException("GUARDIAN_EXISTS", "This person is already a guardian of the student.");
        }
        StudentGuardian guardian = StudentGuardian.builder().studentId(studentId).parentId(parent.getId())
                .relationship(grant.relationship().trim()).createdByUserId(actorUserId).build();
        apply(guardian, grant);
        return guardianRepository.save(guardian);
    }

    @Transactional
    public StudentGuardian update(Integer studentId, Integer guardianParentId, Grant grant) {
        StudentGuardian guardian = guardianRepository.findByStudentIdAndParentId(studentId, guardianParentId)
                .orElseThrow(() -> new ResourceNotFoundException("Guardian not found."));
        if (grant.relationship() != null && !grant.relationship().isBlank()) guardian.setRelationship(grant.relationship().trim());
        apply(guardian, grant);
        return guardianRepository.save(guardian);
    }

    @Transactional
    public void remove(Integer studentId, Integer guardianParentId) {
        StudentGuardian guardian = guardianRepository.findByStudentIdAndParentId(studentId, guardianParentId)
                .orElseThrow(() -> new ResourceNotFoundException("Guardian not found."));
        guardianRepository.delete(guardian);
    }

    private static void apply(StudentGuardian g, Grant grant) {
        if (grant.canView() != null) g.setCanView(grant.canView());
        if (grant.canReceiveNotices() != null) g.setCanReceiveNotices(grant.canReceiveNotices());
        if (grant.canPay() != null) g.setCanPay(grant.canPay());
        if (grant.canPickup() != null) g.setCanPickup(grant.canPickup());
        if (grant.restricted() != null) g.setRestricted(grant.restricted());
        if (grant.restrictionNote() != null) g.setRestrictionNote(grant.restrictionNote().isBlank() ? null : grant.restrictionNote().trim());
        g.setUpdatedAt(java.time.LocalDateTime.now());
    }

    private Parent findParent(Student student, String phone, String email) {
        Integer root = student.getRootTenantId();
        java.util.Optional<Parent> found = java.util.Optional.empty();
        if (email != null && !email.isBlank()) found = parentRepository.findByEmail(email.trim().toLowerCase());
        if (found.isEmpty() && phone != null && !phone.isBlank()) {
            String hash = PhoneBlindIndex.hashOrEmpty(phone.trim());
            if (!hash.isEmpty()) {
                found = parentRepository.findByPhoneHash(hash).stream()
                        .filter(p -> root != null && root.equals(rootOf(p))).findFirst();
            }
        }
        Parent parent = found.orElseThrow(() -> new ResourceNotFoundException(
                "No parent account with this phone or email at this center. Ask them to activate the app first."));
        if (root == null || !root.equals(rootOf(parent))) {
            throw new ForbiddenException("This parent account belongs to another center.");
        }
        return parent;
    }

    private Integer rootOf(Parent parent) {
        return partnerRepository.findById(parent.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }
}
