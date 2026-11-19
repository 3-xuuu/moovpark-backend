package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmLeadAssignmentRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nhận / từ chối / quá hạn / chuyển lead (Phase L). Mỗi test dùng một mã nước riêng chưa ai dùng, vì DB test dùng chung và
 * khách còn lại từ test khác không được làm đổi người được chọn.
 *
 * <p>Tắt lịch của job (chu kỳ rất dài, cron "-") để chỉ test gọi job bằng tay: job chạy nền sẽ xử lý cả dòng PENDING quá
 * hạn mà test đang cố ý tạo.</p>
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=true",
        "app.crm.leads.job-delay-ms=86400000", "app.crm.leads.stale-cron=-"})
@ActiveProfiles("test")
class CrmAssignmentIT extends CrmScopeTestSupport {

    @MockBean EmailService emailService;
    @Autowired CrmAssignmentService assignmentService;
    @Autowired CrmAssignmentJob assignmentJob;
    @Autowired CrmLeadAssignmentRepository assignmentRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired CrmUserSettingsRepository settingsRepository;
    @Autowired CrmGdprService gdprService;
    @Autowired CrmLeadBoardService boardService;

    private Integer create(String country) {
        return contactService.create(new CreateContact("ls-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null, country,
                "test")).id();
    }

    private CrmContact contactOf(Integer id) {
        return contactRepository.findById(id).orElseThrow();
    }

    private CrmLeadAssignment latest(Integer contactId) {
        return assignmentRepository.findByContactIdOrderByCreatedAtDescIdDesc(contactId).get(0);
    }

    private long notifications(Integer userId, String type, Integer contactId) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE user_id = ? AND type = ? AND contact_id = ?",
                Long.class, userId, type, contactId);
    }

    private User sales(String name, String country, boolean manager) {
        User u = user(name, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, manager);
        return u;
    }

    private void expireNow(Integer contactId) {
        jdbc.update("UPDATE crm_lead_assignments SET expires_at = ? WHERE contact_id = ? AND status = 'PENDING'",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), contactId);
    }

    @Test
    @DisplayName("Chia vùng tạo dòng PENDING có hạn nhận, đặt trạng thái PENDING, ghi audit ASSIGNED và gửi LEAD_ASSIGNED")
    void routingCreatesPending() {
        User first = sales("A", "TV", false);
        User second = sales("B", "TV", false);
        Integer id = create("TV");

        CrmContact c = contactOf(id);
        assertEquals(Math.min(first.getId(), second.getId()), c.getOwnerUserId());
        assertEquals("PENDING", c.getAssignmentStatus());
        assertNotNull(c.getAcceptExpiresAt());
        CrmLeadAssignment a = latest(id);
        assertEquals("PENDING", a.getStatus());
        assertEquals("ROUTING", a.getVia());
        assertEquals(1, a.getAttempt());
        assertTrue(a.getExpiresAt().isAfter(LocalDateTime.now()));
        assertTrue(auditRepository.findAll().stream().anyMatch(e -> CrmAuditService.ASSIGNED.equals(e.getAction()) && id.equals(e.getContactId())));
        assertEquals(1, notifications(c.getOwnerUserId(), CrmNotificationService.LEAD_ASSIGNED, id));
    }

    @Test
    @DisplayName("Lead PENDING có trước Phase C chưa có SLA: bấm Nhận bắt đầu lần đo")
    void acceptStartsSlaForLegacyPending() {
        sales("A", "SL", false);
        sales("B", "SL", false);
        Integer id = create("SL");
        Integer ownerId = contactOf(id).getOwnerUserId();
        User owner = userRepository.findById(ownerId).orElseThrow();
        jdbc.update("UPDATE crm_contacts SET sla_status = 'NONE', sla_started_at = NULL, sla_due_at = NULL WHERE id = ?", id);

        assignmentService.accept(id, owner);

        assertEquals(CrmSlaStatus.RUNNING, contactOf(id).getSlaStatus());
        assertNotNull(contactOf(id).getSlaDueAt());
    }

    @Test
    @DisplayName("Chỉ người được giao bấm Nhận được; người khác nhận 404; nhận lần hai cũng 404")
    void onlyAssigneeCanAccept() {
        sales("A", "NR", false);
        sales("B", "NR", false);
        Integer id = create("NR");
        Integer ownerId = contactOf(id).getOwnerUserId();
        User owner = userRepository.findById(ownerId).orElseThrow();
        User stranger = sales("Người lạ", "NR", false);

        assertThrows(ResourceNotFoundException.class, () -> assignmentService.accept(id, stranger));

        var state = assignmentService.accept(id, owner);
        assertEquals("ACCEPTED", state.assignmentStatus());
        assertEquals("ACCEPTED", contactOf(id).getAssignmentStatus());
        assertNull(contactOf(id).getAcceptExpiresAt());
        assertEquals("ACCEPTED", latest(id).getStatus());
        assertThrows(ResourceNotFoundException.class, () -> assignmentService.accept(id, owner));
    }

    @Test
    @DisplayName("Từ chối chuyển sang người kế tiếp và bỏ qua người đã từ chối; từ chối lần hai → ESCALATED và báo giám đốc")
    void declineMovesOnThenEscalates() {
        // Giám đốc đăng ký vùng với vai MARKETING để KHÔNG nằm trong nhóm sales được chia lead (nếu không, giám đốc có thể
        // chính là người từ chối và tự không nhận thông báo của mình).
        User manager = user("GĐ", UserRole.SYSTEM_SALES);
        territory(manager, "CK", UserRole.SYSTEM_MARKETING, true);
        User a = sales("A", "CK", false);
        User b = sales("B", "CK", false);
        Integer id = create("CK");
        User first = userRepository.findById(contactOf(id).getOwnerUserId()).orElseThrow();

        assignmentService.decline(id, first, "WRONG_REGION", null);

        CrmContact afterFirst = contactOf(id);
        assertNotEquals(first.getId(), afterFirst.getOwnerUserId(), "bỏ qua người vừa từ chối");
        assertEquals("PENDING", afterFirst.getAssignmentStatus());
        assertEquals(2, latest(id).getAttempt());
        User second = userRepository.findById(afterFirst.getOwnerUserId()).orElseThrow();

        assignmentService.decline(id, second, "OVERLOADED", null);

        CrmContact escalated = contactOf(id);
        assertEquals("ESCALATED", escalated.getAssignmentStatus());
        assertNull(escalated.getOwnerUserId());
        assertEquals(1, notifications(manager.getId(), CrmNotificationService.LEAD_ESCALATED, id));
        assertEquals(2, notifications(manager.getId(), CrmNotificationService.LEAD_DECLINED, id),
                "mỗi lần từ chối báo giám đốc một lần");
    }

    @Test
    @DisplayName("Từ chối cần lý do hợp lệ; lý do OTHER bắt buộc ghi chú")
    void declineValidatesReason() {
        sales("A", "NU", false);
        Integer id = create("NU");
        User owner = userRepository.findById(contactOf(id).getOwnerUserId()).orElseThrow();

        assertThrows(BusinessException.class, () -> assignmentService.decline(id, owner, "KHONG_CO_MA_NAY", null));
        assertThrows(BusinessException.class, () -> assignmentService.decline(id, owner, "OTHER", "  "));
        assertEquals("PENDING", contactOf(id).getAssignmentStatus(), "từ chối sai không đổi gì");
    }

    @Test
    @DisplayName("Quá hạn → EXPIRED rồi chia cho người khác; chạy job hai lần vẫn chỉ xử lý một lần")
    void expiryReassignsAndJobIsIdempotent() {
        User a = sales("A", "TK", false);
        User b = sales("B", "TK", false);
        Integer id = create("TK");
        Integer firstOwner = contactOf(id).getOwnerUserId();
        Long firstAssignment = latest(id).getId();
        expireNow(id);

        assignmentJob.processExpired();
        assignmentJob.processExpired();

        List<CrmLeadAssignment> rows = assignmentRepository.findByContactIdOrderByCreatedAtDescIdDesc(id);
        assertEquals(2, rows.size(), "một dòng EXPIRED và một dòng PENDING mới, không nhân đôi");
        assertEquals("PENDING", rows.get(0).getStatus());
        assertNotEquals(firstOwner, rows.get(0).getToUserId());
        assertEquals("EXPIRED", assignmentRepository.findById(firstAssignment).orElseThrow().getStatus());
        assertFalse(assignmentService.expireOne(firstAssignment), "dòng đã EXPIRED thì không xử lý lại");
        assertEquals(1, notifications(firstOwner, CrmNotificationService.LEAD_EXPIRED, id));
    }

    @Test
    @DisplayName("Hạn nhận tính theo giờ làm việc: qua cuối tuần ở VN, theo giờ và múi giờ riêng của SG")
    void acceptWindowUsesWorkingTime() {
        ZoneId server = ZoneId.systemDefault();
        // Thứ 6 17:00 giờ VN (giờ làm 08:00-17:30): còn 30 phút hôm đó, 90 phút còn lại tính từ 08:00 thứ 2 → 09:30.
        LocalDateTime vnStart = ZonedDateTime.of(2026, 11, 6, 17, 0, 0, 0, ZoneId.of("Asia/Ho_Chi_Minh"))
                .withZoneSameInstant(server).toLocalDateTime();
        LocalDateTime vnExpected = ZonedDateTime.of(2026, 11, 9, 9, 30, 0, 0, ZoneId.of("Asia/Ho_Chi_Minh"))
                .withZoneSameInstant(server).toLocalDateTime();
        assertEquals(vnExpected, assignmentService.expiryFor("VN", vnStart));

        // Thứ 6 17:00 giờ SG (giờ làm 09:00-18:00): còn 60 phút, 60 phút còn lại từ 09:00 thứ 2 → 10:00.
        LocalDateTime sgStart = ZonedDateTime.of(2026, 11, 6, 17, 0, 0, 0, ZoneId.of("Asia/Singapore"))
                .withZoneSameInstant(server).toLocalDateTime();
        LocalDateTime sgExpected = ZonedDateTime.of(2026, 11, 9, 10, 0, 0, 0, ZoneId.of("Asia/Singapore"))
                .withZoneSameInstant(server).toLocalDateTime();
        assertEquals(sgExpected, assignmentService.expiryFor("SG", sgStart));
    }

    @Test
    @DisplayName("Người đang vắng mặt bị bỏ qua khi chia")
    void awayUserIsSkipped() {
        User away = sales("Vắng", "PN", false);
        User present = sales("Có mặt", "PN", false);
        settingsRepository.save(CrmUserSettings.builder().userId(away.getId())
                .awayFrom(LocalDateTime.now().minusDays(1)).awayUntil(LocalDateTime.now().plusDays(1)).build());
        try {
            Integer id = create("PN");
            assertEquals(present.getId(), contactOf(id).getOwnerUserId());
        } finally {
            settingsRepository.deleteById(away.getId());
        }
    }

    @Test
    @DisplayName("Lead ngâm: giám đốc nhận đúng một thông báo cho mỗi lead trong tuần, chạy lại không báo thêm")
    void staleLeadNotifiesOncePerWeek() {
        User manager = sales("GĐ", "MH", true);
        User rep = sales("Rep", "MH", false);
        Integer id = create("MH");
        assignmentService.accept(id, userRepository.findById(contactOf(id).getOwnerUserId()).orElseThrow());
        jdbc.update("UPDATE crm_contacts SET last_activity_at = ? WHERE id = ?", Timestamp.valueOf(LocalDateTime.now().minusDays(10)), id);

        assignmentService.notifyStale(LocalDateTime.now(), 10_000);
        assignmentService.notifyStale(LocalDateTime.now(), 10_000);

        assertEquals(1, notifications(manager.getId(), CrmNotificationService.LEAD_STALE, id));
    }

    @Test
    @DisplayName("Giám đốc chỉ có một nước không chuyển được lead sang sales ở nước khác; HQ thì được")
    void crossCountryTransferOnlyForHq() {
        User manager = sales("GĐ", "FM", true);
        User local = sales("Local", "FM", false);
        User foreign = sales("Nước khác", "PW", false);
        Integer id = create("FM");
        jdbc.update("UPDATE crm_contacts SET assignment_status = 'ACCEPTED', accept_expires_at = NULL, owner_user_id = ? WHERE id = ?", local.getId(), id);
        jdbc.update("UPDATE crm_lead_assignments SET status = 'CANCELLED' WHERE contact_id = ? AND status = 'PENDING'", id);

        assertThrows(ForbiddenException.class,
                () -> assignmentService.transfer(id, manager, guard.scopeOf(manager), foreign.getId(), null));

        User hq = user("HQ", UserRole.SYSTEM_ADMIN);
        var state = assignmentService.transfer(id, hq, CrmScope.global(hq.getId()), foreign.getId(), "đổi nước");
        assertEquals(foreign.getId(), state.ownerUserId());
        assertEquals("PENDING", state.assignmentStatus());
        assertEquals("TRANSFER", latest(id).getVia());
    }

    @Test
    @DisplayName("Người phụ trách chuyển lead cho sales cùng nước; người không phụ trách và không phải giám đốc bị chặn")
    void ownerTransfersToColleague() {
        User owner = sales("Chủ", "SB", false);
        User colleague = sales("Đồng nghiệp", "SB", false);
        User outsider = sales("Người ngoài", "SB", false);
        Integer id = create("SB");
        jdbc.update("UPDATE crm_contacts SET assignment_status = 'ACCEPTED', accept_expires_at = NULL, owner_user_id = ? WHERE id = ?", owner.getId(), id);
        jdbc.update("UPDATE crm_lead_assignments SET status = 'CANCELLED' WHERE contact_id = ? AND status = 'PENDING'", id);

        assertThrows(ForbiddenException.class,
                () -> assignmentService.transfer(id, outsider, guard.scopeOf(outsider), colleague.getId(), null));

        var state = assignmentService.transfer(id, owner, guard.scopeOf(owner), colleague.getId(), "vắng tuần sau");
        assertEquals(colleague.getId(), state.ownerUserId());
        assertEquals("PENDING", state.assignmentStatus());
        assertEquals(1, notifications(colleague.getId(), CrmNotificationService.LEAD_ASSIGNED, id));
    }

    @Test
    @DisplayName("Giám đốc thu hồi lead về kho chưa gán và huỷ lần gán đang chờ")
    void managerReclaims() {
        User manager = sales("GĐ", "TL", true);
        sales("Rep", "TL", false);
        Integer id = create("TL");
        assertEquals("PENDING", contactOf(id).getAssignmentStatus());

        assignmentService.reclaim(id, manager, guard.scopeOf(manager));

        CrmContact c = contactOf(id);
        assertNull(c.getOwnerUserId());
        assertNull(c.getAssignmentStatus());
        assertEquals("CANCELLED", latest(id).getStatus());
    }

    @Test
    @DisplayName("Trả lead về khi hết người để chia: ESCALATED và lần gán đang chờ bị huỷ, người cũ không nhận được nữa")
    void returnWithNobodyLeftCancelsPending() {
        User manager = user("GĐ", UserRole.SYSTEM_SALES);
        territory(manager, "CC", UserRole.SYSTEM_MARKETING, true);
        User only = sales("Duy nhất", "CC", false);
        Integer id = create("CC");
        assertEquals(only.getId(), contactOf(id).getOwnerUserId());

        assignmentService.transfer(id, manager, CrmScope.global(manager.getId()), null, null);

        CrmContact c = contactOf(id);
        assertEquals("ESCALATED", c.getAssignmentStatus());
        assertNull(c.getOwnerUserId());
        assertEquals("CANCELLED", latest(id).getStatus());
        assertThrows(ResourceNotFoundException.class, () -> assignmentService.accept(id, only));
    }

    @Test
    @DisplayName("Giao lead có kỳ vọng sai (đã có chủ trong khi mong chưa gán) → 409; người đang giữ lead chưa nhận không nhả lặng lẽ được")
    void assignOwnerKeepsConflictCheckAndPendingRelease() {
        User manager = user("GĐ", UserRole.SYSTEM_SALES);
        territory(manager, "CD", UserRole.SYSTEM_MARKETING, true); // ngoài nhóm sales được chia, để chủ lead luôn là rep thường
        User rep = sales("Rep", "CD", false);
        Integer id = create("CD");
        User holder = userRepository.findById(contactOf(id).getOwnerUserId()).orElseThrow();

        var conflict = assertThrows(com.moovpark.moovparkbackend.exceptions.ConflictException.class,
                () -> contactService.assignOwner(id, new com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner(
                        rep.getId(), null, true), manager, guard.scopeOf(manager)));
        assertEquals("CRM_CONFLICT", conflict.getErrorCode());

        var release = assertThrows(BusinessException.class,
                () -> contactService.assignOwner(id, new com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner(null),
                        holder, guard.scopeOf(holder)));
        assertEquals("CRM_LEAD_USE_DECLINE", release.getErrorCode());
        assertEquals("PENDING", contactOf(id).getAssignmentStatus());
    }

    @Test
    @DisplayName("Xoá GDPR: ghi chú từ chối bị xoá, lần gán đang chờ bị huỷ và job quá hạn không chia lại khách đã xoá")
    void gdprErasureScrubsAssignments() {
        sales("A", "CG", false);
        sales("B", "CG", false);
        Integer id = create("CG");
        User first = userRepository.findById(contactOf(id).getOwnerUserId()).orElseThrow();
        assignmentService.decline(id, first, "OTHER", "khách tên Nguyễn Văn A, 0901234567");
        Long pendingId = latest(id).getId();

        gdprService.erase(id, "Yêu cầu của chủ dữ liệu qua email", null);

        assertEquals(0L, jdbc.queryForObject("SELECT count(*) FROM crm_lead_assignments WHERE contact_id = ? AND reason_text IS NOT NULL",
                Long.class, id));
        assertEquals("CANCELLED", assignmentRepository.findById(pendingId).orElseThrow().getStatus());
        assertNull(contactOf(id).getAcceptExpiresAt());
    }

    @Test
    @DisplayName("Ghi chú khi chuyển lead được lưu cho người nhận và bị chặn nếu quá 500 ký tự")
    void transferNoteIsStoredAndBounded() {
        User owner = sales("Chủ", "CF", false);
        User colleague = sales("Đồng nghiệp", "CF", false);
        Integer id = create("CF");
        jdbc.update("UPDATE crm_contacts SET assignment_status = 'ACCEPTED', accept_expires_at = NULL, owner_user_id = ? WHERE id = ?", owner.getId(), id);
        jdbc.update("UPDATE crm_lead_assignments SET status = 'CANCELLED' WHERE contact_id = ? AND status = 'PENDING'", id);

        assertThrows(BusinessException.class, () -> assignmentService.transfer(id, owner, guard.scopeOf(owner), colleague.getId(), "x".repeat(501)));

        assignmentService.transfer(id, owner, guard.scopeOf(owner), colleague.getId(), "khách thích tiếng Anh");
        assertEquals("khách thích tiếng Anh", latest(id).getReasonText());
        // Nhận xong ghi chú vẫn còn: câu cập nhật trạng thái không xoá nó.
        assignmentService.accept(id, colleague);
        assertEquals("khách thích tiếng Anh", latest(id).getReasonText());
    }

    @Test
    @DisplayName("Transfer candidates không nổ khi khách chưa có người phụ trách")
    void transferCandidatesHandlesUnassignedContact() {
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        Integer id = create("CE");
        setOwner(id, null);

        var candidates = boardService.candidates(id, admin, CrmScope.global(admin.getId()));

        assertNotNull(candidates);
    }

    private static void assertNotEquals(Object a, Object b, String message) {
        org.junit.jupiter.api.Assertions.assertNotEquals(a, b, message);
    }

    private static void assertNotEquals(Object a, Object b) {
        org.junit.jupiter.api.Assertions.assertNotEquals(a, b);
    }
}
