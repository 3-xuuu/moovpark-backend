package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * CallerContextService — một nguồn sự thật cho "caller là ai, thấy gì".
 *
 * <p>Cây tenant trong test: ROOT (id 1, CENTER) → ZONE (id 2, PARTNER). Tenant lạ: id 9.</p>
 */
@ExtendWith(MockitoExtension.class)
class CallerContextServiceTest {

    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock TeacherZoneAssignmentRepository zoneAssignmentRepository;
    @Mock ParentRepository parentRepository;
    @Mock StudentRepository studentRepository;
    @Mock StudentClassRepository studentClassRepository;

    @InjectMocks CallerContextService service;

    static final int ROOT = 1, ZONE = 2, OTHER = 9;
    Partner root, zone;

    @BeforeEach
    void tree() {
        root = Partner.builder().name("Root").type(PartnerType.CENTER).build();
        root.setId(ROOT);
        zone = Partner.builder().name("Zone").type(PartnerType.PARTNER).parentId(ROOT).build();
        zone.setId(ZONE);
    }

    private static User user(int id, UserRole... roles) {
        return User.builder().id(id).username("u" + id).roles(Set.of(roles)).build();
    }

    private void stubNode(Partner p) {
        when(partnerRepository.findById(p.getId())).thenReturn(Optional.of(p));
    }

    // ═══════════════════════ resolve — 7 persona ═══════════════════════

    @Nested
    @DisplayName("resolve(): 7 persona")
    class Resolve {

        @Test
        void systemAdmin_byExplicitRole_noTenant() {
            CallerContext ctx = service.resolve(user(100, UserRole.SYSTEM_ADMIN));

            assertThat(ctx.persona()).isEqualTo(Persona.SYSTEM_ADMIN);
            assertThat(ctx.hasTenant()).isFalse();
            assertThatThrownBy(ctx::partnerId).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(ctx::rootId).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void rootOwner_seesAllBranches() {
            when(staffRepository.findByUserId(10)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(10)).thenReturn(Optional.of(root));
            when(partnerRepository.findIdsByParentId(ROOT)).thenReturn(List.of(ZONE));

            CallerContext ctx = service.resolve(user(10, UserRole.CENTER));

            assertThat(ctx.persona()).isEqualTo(Persona.ROOT_OWNER);
            assertThat(ctx.partnerId()).isEqualTo(ROOT);
            assertThat(ctx.rootId()).isEqualTo(ROOT);
            assertThat(ctx.isRootNode()).isTrue();
            assertThat(ctx.isOwner()).isTrue();
            assertThat(ctx.branchId()).isNull();
            assertThat(ctx.visiblePartnerIds()).containsExactly(ROOT, ZONE);
            assertThat(ctx.rootName()).isEqualTo("Root");
        }

        @Test
        void branchOwner_onlyOwnBranch() {
            when(staffRepository.findByUserId(11)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(11)).thenReturn(Optional.of(zone));
            stubNode(root);

            CallerContext ctx = service.resolve(user(11, UserRole.PARTNER));

            assertThat(ctx.persona()).isEqualTo(Persona.BRANCH_OWNER);
            assertThat(ctx.partnerId()).isEqualTo(ZONE);
            assertThat(ctx.rootId()).isEqualTo(ROOT);
            assertThat(ctx.branchId()).isEqualTo(ZONE);
            assertThat(ctx.visiblePartnerIds()).containsExactly(ZONE);
            assertThat(ctx.rootName()).isEqualTo("Root");
        }

        @Test
        void rootStaff_staffBeforeOwner_carriesRoleAndStaffId() {
            Staff s = Staff.builder().partnerId(ROOT).role(StaffRole.RECEPTION).build();
            s.setId(50);
            when(staffRepository.findByUserId(12)).thenReturn(Optional.of(s));
            stubNode(root);
            when(partnerRepository.findIdsByParentId(ROOT)).thenReturn(List.of(ZONE));

            CallerContext ctx = service.resolve(user(12, UserRole.RECEPTION));

            assertThat(ctx.persona()).isEqualTo(Persona.ROOT_STAFF);
            assertThat(ctx.isStaff()).isTrue();
            assertThat(ctx.isOwner()).isFalse();
            assertThat(ctx.staffId()).isEqualTo(50);
            assertThat(ctx.role()).isEqualTo(StaffRole.RECEPTION);
            assertThat(ctx.visiblePartnerIds()).containsExactly(ROOT, ZONE);
        }

        @Test
        void branchStaff_scopedToBranch() {
            Staff s = Staff.builder().partnerId(ZONE).role(StaffRole.SALES).build();
            s.setId(51);
            when(staffRepository.findByUserId(13)).thenReturn(Optional.of(s));
            stubNode(zone);
            stubNode(root);

            CallerContext ctx = service.resolve(user(13, UserRole.SALES));

            assertThat(ctx.persona()).isEqualTo(Persona.BRANCH_STAFF);
            assertThat(ctx.isSales()).isTrue();
            assertThat(ctx.partnerId()).isEqualTo(ZONE);
            assertThat(ctx.rootId()).isEqualTo(ROOT);
            assertThat(ctx.branchId()).isEqualTo(ZONE);
            assertThat(ctx.visibleBranchIds()).isEmpty();
        }

        @Test
        void teacher_rootFromProfile_branchesFromActiveAssignments() {
            Teacher t = Teacher.builder().rootTenantId(ROOT).build();
            t.setId(70);
            when(staffRepository.findByUserId(14)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(14)).thenReturn(Optional.empty());
            when(teacherRepository.findByUserId(14)).thenReturn(Optional.of(t));
            stubNode(root);
            when(zoneAssignmentRepository.findActiveZoneIds(70, AssignmentStatus.ACTIVE)).thenReturn(List.of(ZONE));

            CallerContext ctx = service.resolve(user(14, UserRole.TEACHER));

            assertThat(ctx.persona()).isEqualTo(Persona.TEACHER);
            assertThat(ctx.teacherId()).isEqualTo(70);
            assertThat(ctx.rootId()).isEqualTo(ROOT);
            assertThat(ctx.partnerId()).isEqualTo(ROOT);
            assertThat(ctx.visibleBranchIds()).containsExactly(ZONE);
            assertThat(ctx.isOwner()).isFalse();
            assertThat(ctx.staffId()).isNull();
        }

        @Test
        void teacher_withoutRootTenant_isForbidden_notGuessedFromClient() {
            Teacher t = Teacher.builder().rootTenantId(null).build();
            t.setId(71);
            when(staffRepository.findByUserId(15)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(15)).thenReturn(Optional.empty());
            when(teacherRepository.findByUserId(15)).thenReturn(Optional.of(t));

            assertThatThrownBy(() -> service.resolve(user(15, UserRole.TEACHER)))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void parent_hasNoTenant_onlyChildren() {
            Parent p = Parent.builder().build();
            p.setId(80);
            Student c1 = Student.builder().parentId(80).build(); c1.setId(201);
            Student c2 = Student.builder().parentId(80).build(); c2.setId(202);
            when(staffRepository.findByUserId(16)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(16)).thenReturn(Optional.empty());
            when(teacherRepository.findByUserId(16)).thenReturn(Optional.empty());
            when(parentRepository.findByUserId(16)).thenReturn(Optional.of(p));
            when(studentRepository.findByParentId(80)).thenReturn(List.of(c1, c2));

            CallerContext ctx = service.resolve(user(16, UserRole.PARENT));

            assertThat(ctx.persona()).isEqualTo(Persona.PARENT);
            assertThat(ctx.parentId()).isEqualTo(80);
            assertThat(ctx.studentIds()).containsExactly(201, 202);
            assertThat(ctx.hasTenant()).isFalse();
            // Quyết định 21/09/2026: phụ huynh KHÔNG có tenant — mọi accessor tenant fail-closed.
            assertThatThrownBy(ctx::partnerId).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(ctx::rootId).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(ctx::visiblePartnerIds).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void unknownPrincipal_isForbidden_neverFallback() {
            when(staffRepository.findByUserId(17)).thenReturn(Optional.empty());
            when(partnerRepository.findByUserId(17)).thenReturn(Optional.empty());
            when(teacherRepository.findByUserId(17)).thenReturn(Optional.empty());
            when(parentRepository.findByUserId(17)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.resolve(user(17, UserRole.CENTER)))
                    .isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.resolve(null)).isInstanceOf(ForbiddenException.class);
        }
    }

    // ═══════════════════════ node / zone / template ═══════════════════════

    private CallerContext rootOwner() {
        return new CallerContext(Persona.ROOT_OWNER, ROOT, ROOT, true, null, null, true, "Root", "Root",
                List.of(ZONE), null, null, List.of());
    }

    private CallerContext rootStaff() {
        return new CallerContext(Persona.ROOT_STAFF, ROOT, ROOT, true, 50, StaffRole.ACADEMIC, false, "Root", "Root",
                List.of(ZONE), null, null, List.of());
    }

    private CallerContext branchStaff() {
        return new CallerContext(Persona.BRANCH_STAFF, ZONE, ROOT, false, 51, StaffRole.RECEPTION, false, "Zone", "Root",
                List.of(), null, null, List.of());
    }

    private CallerContext teacher() {
        return new CallerContext(Persona.TEACHER, ROOT, ROOT, true, null, null, false, "Root", "Root",
                List.of(ZONE), 70, null, List.of());
    }

    private CallerContext parent() {
        return new CallerContext(Persona.PARENT, null, null, false, null, null, false, null, null,
                List.of(), null, 80, List.of(201));
    }

    private CallerContext admin() {
        return new CallerContext(Persona.SYSTEM_ADMIN, null, null, false, null, null, false, null, null,
                List.of(), null, null, List.of());
    }

    @Nested
    @DisplayName("requireNodeInScope / ownsNode")
    class Node {

        @Test
        void root_ownsSelfAndChildren_notStranger() {
            assertThat(service.requireNodeInScope(rootOwner(), null)).isEqualTo(ROOT);
            assertThat(service.requireNodeInScope(rootOwner(), ZONE)).isEqualTo(ZONE);
            assertThatThrownBy(() -> service.requireNodeInScope(rootOwner(), OTHER))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void branch_ownsOnlySelf() {
            assertThat(service.ownsNode(branchStaff(), ZONE)).isTrue();
            assertThat(service.ownsNode(branchStaff(), ROOT)).isFalse();
            assertThatThrownBy(() -> service.requireNodeInScope(branchStaff(), ROOT))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void parentAndAdmin_haveNoNode() {
            assertThatThrownBy(() -> service.requireNodeInScope(parent(), null)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireNodeInScope(parent(), ROOT)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireNodeInScope(admin(), ROOT)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    @DisplayName("requireZone (thay ZoneScopeResolver)")
    class Zone {

        @Test
        void branchCaller_ignoresExplicitZone() {
            assertThat(service.requireZone(branchStaff(), OTHER, true)).isEqualTo(ZONE);
        }

        @Test
        void rootRead_withoutZone_isRoot_write_requiresZone() {
            assertThat(service.requireZone(rootOwner(), null, false)).isEqualTo(ROOT);
            assertThatThrownBy(() -> service.requireZone(rootOwner(), null, true))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void rootExplicitZone_mustBeOwnChild() {
            assertThat(service.requireZone(rootOwner(), ZONE, true)).isEqualTo(ZONE);
            assertThatThrownBy(() -> service.requireZone(rootOwner(), OTHER, false))
                    .isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    @DisplayName("templateScope (thay TemplateScopeResolver)")
    class Template {

        @Test
        void rootOwner_chainScope() {
            assertThat(service.templateScope(rootOwner())).isEqualTo(new TemplateScope(ROOT, null, false, null));
        }

        @Test
        void rootStaff_allBranches() {
            assertThat(service.templateScope(rootStaff())).isEqualTo(new TemplateScope(ROOT, null, true, null));
        }

        @Test
        void branch_branchScope() {
            assertThat(service.templateScope(branchStaff())).isEqualTo(new TemplateScope(ROOT, ZONE, false, null));
        }

        @Test
        void teacher_assignedZonesOnly() {
            assertThat(service.templateScope(teacher())).isEqualTo(new TemplateScope(ROOT, null, false, List.of(ZONE)));
        }

        @Test
        void parentAndAdmin_forbidden_noFallback() {
            // H12 FO-3: trước đây PARENT nhận Scope(fallback từ client, allBranches=true).
            assertThatThrownBy(() -> service.templateScope(parent())).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.templateScope(admin())).isInstanceOf(ForbiddenException.class);
        }
    }

    // ═══════════════════════ student / teacher / parent ═══════════════════════

    @Nested
    @DisplayName("requireStudent")
    class StudentScope {

        Student ownChild = Student.builder().parentId(80).rootTenantId(ROOT).build();
        Student stranger = Student.builder().parentId(81).rootTenantId(OTHER).build();

        @BeforeEach
        void ids() {
            ownChild.setId(201);
            stranger.setId(301);
        }

        @Test
        void parent_onlyOwnChild_viaParentIdNotTenant() {
            when(studentRepository.findById(201)).thenReturn(Optional.of(ownChild));
            when(studentRepository.findById(301)).thenReturn(Optional.of(stranger));

            assertThat(service.requireStudent(parent(), 201)).isSameAs(ownChild);
            assertThatThrownBy(() -> service.requireStudent(parent(), 301)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void teacher_onlyStudentsInTaughtClasses() {
            when(studentClassRepository.findActiveStudentIdsTaughtByTeacher(List.of(201), 70)).thenReturn(List.of(201));
            when(studentClassRepository.findActiveStudentIdsTaughtByTeacher(List.of(301), 70)).thenReturn(List.of());
            when(studentRepository.findById(201)).thenReturn(Optional.of(ownChild));

            assertThat(service.requireStudent(teacher(), 201)).isSameAs(ownChild);
            assertThatThrownBy(() -> service.requireStudent(teacher(), 301)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void rootStaff_sameRootTenant() {
            when(studentRepository.findByIdAndRootTenantId(201, ROOT)).thenReturn(Optional.of(ownChild));
            when(studentRepository.findByIdAndRootTenantId(301, ROOT)).thenReturn(Optional.empty());

            assertThat(service.requireStudent(rootStaff(), 201)).isSameAs(ownChild);
            assertThatThrownBy(() -> service.requireStudent(rootStaff(), 301)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void branchStaff_zoneScopeQuery() {
            when(studentRepository.findByIdInZoneScope(201, ZONE)).thenReturn(Optional.of(ownChild));
            when(studentRepository.findByIdInZoneScope(301, ZONE)).thenReturn(Optional.empty());

            assertThat(service.requireStudent(branchStaff(), 201)).isSameAs(ownChild);
            assertThatThrownBy(() -> service.requireStudent(branchStaff(), 301)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void admin_forbidden_and_nullId_forbidden() {
            assertThatThrownBy(() -> service.requireStudent(admin(), 201)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireStudent(rootOwner(), null)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    @DisplayName("requireTeacher / requireParent / requireChild")
    class Identity {

        @Test
        void teacher_onlySelf() {
            assertThat(service.requireTeacher(teacher(), null)).isEqualTo(70);
            assertThat(service.requireTeacher(teacher(), 70)).isEqualTo(70);
            assertThatThrownBy(() -> service.requireTeacher(teacher(), 71)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void tenant_teacherMustBelongToSameRoot() {
            Teacher mine = Teacher.builder().rootTenantId(ROOT).build(); mine.setId(70);
            Teacher other = Teacher.builder().rootTenantId(OTHER).build(); other.setId(72);
            when(teacherRepository.findById(70)).thenReturn(Optional.of(mine));
            when(teacherRepository.findById(72)).thenReturn(Optional.of(other));

            assertThat(service.requireTeacher(rootStaff(), 70)).isEqualTo(70);
            assertThatThrownBy(() -> service.requireTeacher(rootStaff(), 72)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireTeacher(rootStaff(), null)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void parentAndAdmin_cannotActAsTeacher() {
            assertThatThrownBy(() -> service.requireTeacher(parent(), 70)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireTeacher(admin(), 70)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void requireParent_selfOnly_othersForbidden() {
            assertThat(service.requireParent(parent(), null)).isEqualTo(80);
            assertThat(service.requireParent(parent(), 80)).isEqualTo(80);
            assertThatThrownBy(() -> service.requireParent(parent(), 81)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.requireParent(rootOwner(), null)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void requireChild_isParentThenOwnStudent() {
            Student child = Student.builder().parentId(80).build(); child.setId(201);
            when(studentRepository.findById(201)).thenReturn(Optional.of(child));

            assertThat(service.requireChild(parent(), 201)).isSameAs(child);
            assertThatThrownBy(() -> service.requireChild(teacher(), 201)).isInstanceOf(ForbiddenException.class);
        }
    }

    // ═══════════════════════ tương thích ═══════════════════════

    @Test
    @DisplayName("Constructor 8 tham số (code cũ) suy đúng persona tenant")
    void legacyConstructor_derivesPersona() {
        assertThat(new CallerContext(ROOT, ROOT, true, null, null, true, "R", "R").persona()).isEqualTo(Persona.ROOT_OWNER);
        assertThat(new CallerContext(ZONE, ROOT, false, null, null, true, "Z", "R").persona()).isEqualTo(Persona.BRANCH_OWNER);
        assertThat(new CallerContext(ROOT, ROOT, true, 1, StaffRole.HR, false, "R", "R").persona()).isEqualTo(Persona.ROOT_STAFF);
        assertThat(new CallerContext(ZONE, ROOT, false, 1, StaffRole.SALES, false, "Z", "R").persona()).isEqualTo(Persona.BRANCH_STAFF);
        assertThat(new CallerContext(ZONE, ROOT, false, 1, StaffRole.SALES, false, "Z", "R").isBranchOwner()).isFalse();
    }
}
