package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmLeadAssignmentRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vòng đời một lead: giao, nhận, từ chối, quá hạn, chuyển, thu hồi. Mọi lần gán tạo một dòng PENDING với hạn nhận tính theo
 * GIỜ LÀM VIỆC của nước khách; người nhận không bấm Nhận kịp thì lead tự chia cho người kế tiếp, hết lượt thì ESCALATED
 * và báo giám đốc.
 *
 * <p>WHY chuyển trạng thái bằng {@code decideIfPending} (một câu UPDATE có điều kiện) chứ không đọc rồi ghi: người dùng bấm
 * Nhận đúng lúc job xử lý quá hạn thì chỉ một bên thắng; bên thua nhận 0 dòng và dừng, không có lead hai chủ.</p>
 *
 * <p>WHY sai người trả 404 chứ không 403: Rep B không được biết lead của Rep A tồn tại.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAssignmentService {

    /** Lý do từ chối cho phép; OTHER bắt buộc kèm ghi chú. */
    public static final Set<String> DECLINE_REASONS = Set.of("WRONG_REGION", "OVERLOADED", "ALREADY_HANDLED", "NOT_A_LEAD",
            "LANGUAGE", "AWAY", "OTHER");

    private static final String SALES = UserRole.SYSTEM_SALES.name();
    private static final int EXPIRE_BATCH = 100;

    /** Trạng thái lead trả về cho web sau mỗi thao tác. */
    public record LeadState(Integer contactId, Integer ownerUserId, String assignmentStatus, LocalDateTime expiresAt) {
    }

    private final CrmContactRepository contactRepository;
    private final CrmLeadAssignmentRepository assignmentRepository;
    private final CrmRoutingService routingService;
    private final CrmNotificationService notificationService;
    private final CrmAuditService auditService;
    private final CrmMarkets markets;
    private final CrmLeadConfig config;
    private final UserRepository userRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final CrmManagers managers;
    private final CrmSlaService slaService;

    public boolean enabled() {
        return config.enabled();
    }

    /** Hạn nhận: {@code now} cộng thời gian làm việc của nước khách (qua cuối tuần, ngày lễ, theo múi giờ nước đó). */
    public LocalDateTime expiryFor(String country, LocalDateTime now) {
        ZoneId server = ZoneId.systemDefault();
        Instant end = markets.calendarFor(country).plusWorkingTime(now.atZone(server).toInstant(), config.acceptWindow());
        return LocalDateTime.ofInstant(end, server);
    }

    // ------------------------------------------------------------------ giao

    /**
     * Giao khách cho {@code toUserId}. Sửa thẳng entity đang được quản lý (gọi trong transaction của người gọi).
     *
     * <p>Tự nhận từ kho vùng (CLAIM) hoặc giám đốc tự giao cho mình là ACCEPTED ngay: không ai cần "nhận" việc mình chủ động
     * lấy. Lần gán PENDING cũ của khách (nếu có) bị huỷ để giữ đúng một dòng PENDING.</p>
     */
    @Transactional
    public CrmLeadAssignment offer(CrmContact contact, Integer toUserId, String via, Integer actorUserId, int attempt) {
        LocalDateTime now = LocalDateTime.now();
        boolean immediate = CrmLeadAssignment.VIA_CLAIM.equals(via) || toUserId.equals(actorUserId);
        Integer fromUserId = contact.getOwnerUserId();
        assignmentRepository.findFirstByContactIdAndStatus(contact.getId(), CrmLeadAssignment.PENDING)
                .ifPresent(old -> assignmentRepository.decideIfPending(old.getId(), CrmLeadAssignment.CANCELLED, now,
                        actorUserId, null, null));

        contact.setOwnerUserId(toUserId);
        contact.setOwnerAssignedAt(now);
        // Gán người phụ trách = bắt đầu lần đo SLA mới, kể cả khi chuyển từ người cũ sang người mới.
        slaService.startOn(contact, now);
        LocalDateTime expiresAt = immediate ? null : expiryFor(contact.getCountry(), now);
        contact.setAssignmentStatus(immediate ? CrmLeadAssignment.ACCEPTED : CrmLeadAssignment.PENDING);
        contact.setAcceptExpiresAt(expiresAt);
        contactRepository.save(contact);

        CrmLeadAssignment row = assignmentRepository.saveAndFlush(CrmLeadAssignment.builder()
                .contactId(contact.getId()).toUserId(toUserId).fromUserId(fromUserId).via(via)
                .status(immediate ? CrmLeadAssignment.ACCEPTED : CrmLeadAssignment.PENDING)
                .attempt(attempt).createdAt(now)
                .expiresAt(expiresAt)
                .decidedAt(immediate ? now : null).decidedBy(immediate ? toUserId : null)
                .build());

        Map<String, Object> detail = new HashMap<>();
        detail.put("toUserId", toUserId);
        detail.put("via", via);
        detail.put("attempt", attempt);
        if (fromUserId != null) detail.put("fromUserId", fromUserId);
        auditService.record(CrmAuditService.ASSIGNED, actorUserId, contact.getId(), null, detail);

        if (!immediate) {
            notificationService.notify(toUserId, CrmNotificationService.LEAD_ASSIGNED, contact.getId(),
                    Map.of("country", String.valueOf(contact.getCountry()), "attempt", attempt),
                    "assigned:" + row.getId());
        }
        return row;
    }

    /**
     * Đường vào của {@code CrmContactService#assignOwner} khi Phase L bật (đã kiểm quyền và vùng ở đó).
     * Tự nhận khách chưa ai phụ trách là CLAIM; mọi trường hợp khác (giám đốc giao) là MANAGER.
     */
    @Transactional
    public LeadState offerByActor(CrmContact contact, Integer toUserId, User actor) {
        return offerByActor(contact, toUserId, actor, null, false);
    }

    /**
     * Như trên, kèm kiểm "người phụ trách vừa đổi" (khoá lạc quan của web): {@code expectedOwner} hoặc
     * {@code expectUnassigned}. WHY khoá dòng khách rồi đọc lại: so sánh với bản đọc từ trước thì hai giám đốc cùng giao một
     * lead đều qua kiểm và người sau ghi đè người trước; khoá {@code FOR UPDATE} và làm mới entity đặt hai lần giao vào hàng
     * nối tiếp, lần sau thấy chủ mới và nhận 409.
     */
    @Transactional
    public LeadState offerByActor(CrmContact contact, Integer toUserId, User actor, Integer expectedOwner, boolean expectUnassigned) {
        lockFresh(contact);
        checkExpectation(contact, expectedOwner, expectUnassigned);
        if (toUserId.equals(contact.getOwnerUserId())) {
            return state(contact);
        }
        boolean claim = actor != null && toUserId.equals(actor.getId()) && contact.getOwnerUserId() == null;
        offer(contact, toUserId, claim ? CrmLeadAssignment.VIA_CLAIM : CrmLeadAssignment.VIA_MANAGER,
                actor == null ? null : actor.getId(), 1);
        return state(contact);
    }

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private void lockFresh(CrmContact contact) {
        entityManager.refresh(contact, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    }

    private static void checkExpectation(CrmContact contact, Integer expectedOwner, boolean expectUnassigned) {
        boolean ownerChanged = expectedOwner != null && !expectedOwner.equals(contact.getOwnerUserId());
        if (ownerChanged || (expectUnassigned && contact.getOwnerUserId() != null)) {
            throw new ConflictException("CRM_CONFLICT", "Người phụ trách vừa được đổi. Hãy tải lại rồi thử lại");
        }
    }

    /**
     * Bỏ người phụ trách theo yêu cầu qua {@code assignOwner(null)}. Người đang giữ lead CHƯA nhận không được nhả lặng lẽ:
     * phải Từ chối để có lý do, báo giám đốc và chia lại cho người kế tiếp. Giám đốc và HQ thu hồi thì được.
     */
    @Transactional
    public LeadState releaseByActor(CrmContact contact, User actor, CrmScope scope, Integer expectedOwner, boolean expectUnassigned) {
        lockFresh(contact);
        checkExpectation(contact, expectedOwner, expectUnassigned);
        if (contact.getOwnerUserId() == null) {
            return state(contact);
        }
        boolean pendingOwner = actor != null && actor.getId().equals(contact.getOwnerUserId())
                && CrmLeadAssignment.PENDING.equals(contact.getAssignmentStatus());
        if (pendingOwner && !scope.canReassignIn(contact.getCountry())) {
            throw new BusinessException("CRM_LEAD_USE_DECLINE", "Lead chưa nhận: hãy bấm Từ chối và chọn lý do");
        }
        clear(contact, actor == null ? null : actor.getId(), CrmAuditService.RECLAIMED);
        return state(contact);
    }

    // ------------------------------------------------------------------ nhận / từ chối

    @Transactional
    public LeadState accept(Integer contactId, User actor) {
        CrmLeadAssignment pending = pendingFor(contactId, actor);
        LocalDateTime now = LocalDateTime.now();
        if (assignmentRepository.decideIfPending(pending.getId(), CrmLeadAssignment.ACCEPTED, now, actor.getId(), null, null) == 0) {
            throw new ConflictException("CRM_LEAD_NOT_PENDING", "Lead này vừa được xử lý hoặc đã quá hạn. Hãy tải lại");
        }
        CrmContact contact = requireContact(contactId);
        contact.setAssignmentStatus(CrmLeadAssignment.ACCEPTED);
        contact.setAcceptExpiresAt(null);
        // Lead PENDING có trước migration Phase C chưa có SLA: nhận xong mới bắt đầu đo.
        if (contact.getSlaStatus() == CrmSlaStatus.NONE) slaService.startOn(contact, now);
        contactRepository.save(contact);
        // Sales bấm Nhận = lead đã đủ điều kiện bán (SQL). Chỉ nâng lên, không đè CUSTOMER hay DISQUALIFIED.
        contactRepository.raiseLifecycle(contactId, CrmLifecycle.SQL, CrmLifecycle.below(CrmLifecycle.SQL));
        auditService.record(CrmAuditService.ACCEPTED, actor.getId(), contactId, null, Map.of("attempt", pending.getAttempt()));
        return state(contact);
    }

    @Transactional
    public LeadState decline(Integer contactId, User actor, String reasonCode, String reasonText) {
        String code = reasonCode == null ? "" : reasonCode.trim().toUpperCase();
        if (!DECLINE_REASONS.contains(code)) {
            throw new BusinessException("CRM_DECLINE_REASON_INVALID", "Lý do từ chối không hợp lệ");
        }
        String text = reasonText == null || reasonText.isBlank() ? null : reasonText.trim();
        if ("OTHER".equals(code) && text == null) {
            throw new BusinessException("CRM_DECLINE_NOTE_REQUIRED", "Lý do khác cần ghi chú");
        }
        if (text != null && text.length() > 500) {
            throw new BusinessException("CRM_DECLINE_NOTE_TOO_LONG", "Ghi chú tối đa 500 ký tự");
        }
        CrmLeadAssignment pending = pendingFor(contactId, actor);
        if (assignmentRepository.decideIfPending(pending.getId(), CrmLeadAssignment.DECLINED, LocalDateTime.now(),
                actor.getId(), code, text) == 0) {
            throw new ConflictException("CRM_LEAD_NOT_PENDING", "Lead này vừa được xử lý hoặc đã quá hạn. Hãy tải lại");
        }
        CrmContact contact = requireContact(contactId);
        // Ghi chú tự do KHÔNG vào nhật ký (có thể chứa thông tin khách); nhật ký chỉ giữ mã lý do.
        auditService.record(CrmAuditService.DECLINED, actor.getId(), contactId, null,
                Map.of("reasonCode", code, "attempt", pending.getAttempt()));
        notificationService.notifyAll(managers.of(contact.getCountry(), actor.getId()), CrmNotificationService.LEAD_DECLINED,
                contactId, Map.of("country", String.valueOf(contact.getCountry()), "reasonCode", code),
                "declined:" + pending.getId());
        reassignOrEscalate(contact, pending.getAttempt(), pending.getId());
        return state(contact);
    }

    // ------------------------------------------------------------------ quá hạn (job)

    /** Id các lần gán đã quá hạn; job gọi {@link #expireOne} cho từng id để mỗi lead một transaction. */
    @Transactional(readOnly = true)
    public List<Long> dueIds(LocalDateTime now) {
        return assignmentRepository.findExpired(now, PageRequest.of(0, EXPIRE_BATCH)).stream()
                .map(CrmLeadAssignment::getId).toList();
    }

    /**
     * Xử lý một lần gán quá hạn.
     *
     * @return true nếu lần này thực sự chuyển PENDING → EXPIRED; false nếu đã có bên khác xử lý trước (người dùng vừa
     * bấm, hoặc node khác)
     */
    @Transactional
    public boolean expireOne(Long assignmentId) {
        CrmLeadAssignment a = assignmentRepository.findById(assignmentId).orElse(null);
        if (a == null) {
            return false;
        }
        if (assignmentRepository.decideIfPending(assignmentId, CrmLeadAssignment.EXPIRED, LocalDateTime.now(), null,
                "TIMEOUT", null) == 0) {
            return false;
        }
        CrmContact contact = requireContact(a.getContactId());
        if (contact.getErasedAt() != null) {
            // Khách đã bị xoá theo GDPR: không chia lại, không thông báo. Dòng đã được đóng ở trên.
            return true;
        }
        auditService.record(CrmAuditService.EXPIRED, null, contact.getId(), null,
                Map.of("toUserId", a.getToUserId(), "attempt", a.getAttempt()));
        Set<Integer> told = managers.of(contact.getCountry(), null);
        told.add(a.getToUserId());
        notificationService.notifyAll(told, CrmNotificationService.LEAD_EXPIRED, contact.getId(),
                Map.of("country", String.valueOf(contact.getCountry())), "expired:" + assignmentId);
        reassignOrEscalate(contact, a.getAttempt(), assignmentId);
        return true;
    }

    /**
     * Người nhận vừa bị khoá tài khoản (màn Đội của tôi): mọi lead đang chờ họ nhận bị huỷ và chia lại như lead quá hạn
     * (routing bỏ qua người đã khoá; hết lượt thì lên hàng chờ của giám đốc). Gọi SAU khi đã tắt tài khoản trong cùng
     * transaction, để routing không chọn lại chính người này.
     *
     * @return số lead đã trả về
     */
    @Transactional
    public int releasePendingOf(Integer userId, Integer actorUserId) {
        int released = 0;
        for (CrmLeadAssignment a : assignmentRepository.findByToUserIdAndStatus(userId, CrmLeadAssignment.PENDING)) {
            if (assignmentRepository.decideIfPending(a.getId(), CrmLeadAssignment.CANCELLED, LocalDateTime.now(), actorUserId,
                    "OWNER_LOCKED", null) == 0) {
                continue;
            }
            CrmContact contact = requireContact(a.getContactId());
            if (contact.getErasedAt() != null) continue;
            Set<Integer> excluded = new LinkedHashSet<>(assignmentRepository.refusedBy(contact.getId()));
            excluded.add(userId);
            pickOrEscalate(contact, excluded, a.getAttempt() + 1, "locked:" + a.getId());
            released++;
        }
        return released;
    }

    // ------------------------------------------------------------------ chuyển / giao / thu hồi

    /**
     * Chuyển lead. Người phụ trách (đã nhận) chuyển cho sales cùng nước; giám đốc nước (hoặc HQ) chuyển bất cứ lúc nào.
     * {@code toUserId} null = trả về để hệ thống chia lại cho người khác. Người nhận phải bấm Nhận.
     */
    @Transactional
    public LeadState transfer(Integer contactId, User actor, CrmScope scope, Integer toUserId, String note) {
        requireEnabled();
        CrmContact contact = requireContact(contactId);
        boolean isOwner = actor.getId().equals(contact.getOwnerUserId())
                && CrmLeadAssignment.ACCEPTED.equals(contact.getAssignmentStatus());
        if (!isOwner && !scope.canReassignIn(contact.getCountry())) {
            throw new ForbiddenException("Chỉ người phụ trách hoặc giám đốc nước mới chuyển được lead này");
        }
        if (toUserId == null) {
            // Trả về: chia lại cho người khác, bỏ qua chính người đang giữ.
            Set<Integer> skip = new LinkedHashSet<>();
            if (contact.getOwnerUserId() != null) skip.add(contact.getOwnerUserId());
            Integer from = contact.getOwnerUserId();
            auditService.record(CrmAuditService.TRANSFERRED, actor.getId(), contactId, null,
                    mapOf("fromUserId", from, "toUserId", null));
            pickOrEscalate(contact, skip, 1, "returned:" + contactId + ":" + System.nanoTime());
            return state(contact);
        }
        requireValidTarget(contact, toUserId, scope);
        if (toUserId.equals(contact.getOwnerUserId())) {
            throw new BusinessException("CRM_TRANSFER_SAME_OWNER", "Lead đang thuộc người này rồi");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        if (cleanNote != null && cleanNote.length() > 500) {
            throw new BusinessException("CRM_TRANSFER_NOTE_TOO_LONG", "Ghi chú tối đa 500 ký tự");
        }
        Integer from = contact.getOwnerUserId();
        CrmLeadAssignment row = offer(contact, toUserId, CrmLeadAssignment.VIA_TRANSFER, actor.getId(), 1);
        // Ghi chú đi cùng lần gán để người nhận đọc được (nhật ký gán); nhật ký audit chỉ giữ cờ có/không để khỏi chứa chữ tự do.
        if (cleanNote != null) {
            row.setReasonText(cleanNote);
            assignmentRepository.save(row);
        }
        auditService.record(CrmAuditService.TRANSFERRED, actor.getId(), contactId, null,
                mapOf("fromUserId", from, "toUserId", toUserId, "hasNote", cleanNote != null));
        Set<Integer> told = managers.of(contact.getCountry(), actor.getId());
        told.remove(toUserId);
        notificationService.notifyAll(told, CrmNotificationService.LEAD_TRANSFERRED, contactId,
                Map.of("country", String.valueOf(contact.getCountry())),
                "transferred:" + contactId + ":" + System.nanoTime());
        return state(contact);
    }

    /** Giám đốc giao lead cho một sales (người đó phải bấm Nhận, trừ khi giám đốc tự giao cho mình). */
    @Transactional
    public LeadState assign(Integer contactId, User actor, CrmScope scope, Integer toUserId) {
        requireEnabled();
        CrmContact contact = requireContact(contactId);
        if (!scope.canReassignIn(contact.getCountry())) {
            throw new ForbiddenException("Chỉ giám đốc nước mới giao lead");
        }
        requireValidTarget(contact, toUserId, scope);
        if (toUserId.equals(contact.getOwnerUserId())) {
            throw new BusinessException("CRM_TRANSFER_SAME_OWNER", "Lead đang thuộc người này rồi");
        }
        return offerByActor(contact, toUserId, actor);
    }

    /**
     * Giao nhiều lead cho một sales trong MỘT transaction: một lead sai quyền hoặc sai vùng thì ném lỗi và cả lô quay lại,
     * để giám đốc không phải đoán lead nào đã đi. Lead đã thuộc đúng người đó thì bỏ qua.
     */
    @Transactional
    public List<LeadState> assignAll(List<Integer> contactIds, User actor, CrmScope scope, Integer toUserId) {
        requireEnabled();
        List<LeadState> out = new java.util.ArrayList<>();
        for (Integer id : new LinkedHashSet<>(contactIds)) {
            CrmContact contact = requireContact(id);
            if (toUserId.equals(contact.getOwnerUserId())) {
                out.add(state(contact));
                continue;
            }
            out.add(assign(id, actor, scope, toUserId));
        }
        return out;
    }

    /** Thu hồi: lead về kho chưa gán của nước (huỷ lần gán đang chờ nếu có). Chỉ giám đốc nước hoặc HQ. */
    @Transactional
    public LeadState reclaim(Integer contactId, User actor, CrmScope scope) {
        requireEnabled();
        CrmContact contact = requireContact(contactId);
        if (!scope.canReassignIn(contact.getCountry())) {
            throw new ForbiddenException("Chỉ giám đốc nước mới thu hồi lead");
        }
        clear(contact, actor.getId(), CrmAuditService.RECLAIMED);
        return state(contact);
    }

    /** Bỏ người phụ trách (người phụ trách tự nhả, hoặc giám đốc thu hồi). Không kiểm quyền: người gọi đã kiểm. */
    @Transactional
    public void clear(CrmContact contact, Integer actorUserId, String auditAction) {
        LocalDateTime now = LocalDateTime.now();
        assignmentRepository.findFirstByContactIdAndStatus(contact.getId(), CrmLeadAssignment.PENDING)
                .ifPresent(p -> assignmentRepository.decideIfPending(p.getId(), CrmLeadAssignment.CANCELLED, now, actorUserId,
                        null, null));
        Integer from = contact.getOwnerUserId();
        contact.setOwnerUserId(null);
        contact.setOwnerAssignedAt(null);
        contact.setAssignmentStatus(null);
        contact.setAcceptExpiresAt(null);
        slaService.clearOn(contact);
        contactRepository.save(contact);
        auditService.record(auditAction, actorUserId, contact.getId(), null, mapOf("fromUserId", from));
    }

    // ------------------------------------------------------------------ lead ngâm

    /**
     * Báo giám đốc các lead đã nhận nhưng {@code staleDays} ngày không có hoạt động. Mỗi lead tối đa một thông báo mỗi
     * tuần ISO (khoá chống trùng có tuần), nên job chạy lại không báo thêm.
     *
     * @return số thông báo mới
     */
    @Transactional
    public int notifyStale(LocalDateTime now, int maxLeads) {
        LocalDateTime cutoff = now.minusDays(config.staleDays());
        // Tuần ISO tính theo ngày của múi giờ CRM, không theo giờ máy chủ (UTC): quanh nửa đêm chủ nhật máy chủ còn ở tuần cũ.
        java.time.LocalDate crmDay = markets.defaultCalendar().dateOf(now);
        String week = crmDay.get(java.time.temporal.IsoFields.WEEK_BASED_YEAR) + "W" + crmDay.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        int created = 0;
        int afterId = 0;
        int seen = 0;
        // Giám đốc theo nước: vài nước phân biệt cho hàng nghìn lead, tra một lần mỗi nước thay vì mỗi lead (3 truy vấn).
        Map<String, Set<Integer>> managerCache = new HashMap<>();
        while (seen < maxLeads) {
            List<CrmContact> page = contactRepository.findStale(cutoff, afterId, PageRequest.of(0, 200));
            if (page.isEmpty()) break;
            for (CrmContact c : page) {
                afterId = c.getId();
                seen++;
                for (Integer manager : managerCache.computeIfAbsent(String.valueOf(c.getCountry()), k -> managers.of(c.getCountry(), null))) {
                    if (notificationService.notify(manager, CrmNotificationService.LEAD_STALE, c.getId(),
                            Map.of("country", String.valueOf(c.getCountry()), "ownerUserId", c.getOwnerUserId()),
                            "stale:" + c.getId() + ":" + week + ":u" + manager) != null) {
                        created++;
                    }
                }
            }
        }
        return created;
    }

    // ------------------------------------------------------------------ nội bộ

    /**
     * Sau từ chối hoặc quá hạn: chia cho người kế tiếp, hoặc ESCALATED nếu hết lượt hay hết người.
     * {@code previousAttempt} là lần gán vừa thất bại; lần mới là {@code previousAttempt + 1}.
     */
    private void reassignOrEscalate(CrmContact contact, int previousAttempt, Long fromAssignmentId) {
        Set<Integer> refused = new LinkedHashSet<>(assignmentRepository.refusedBy(contact.getId()));
        pickOrEscalate(contact, refused, previousAttempt + 1, "escalated:" + fromAssignmentId);
    }

    private void pickOrEscalate(CrmContact contact, Set<Integer> excluded, int attempt, String escalateKey) {
        Integer next = null;
        if (attempt <= config.maxAutoReassign()) {
            next = routingService.pick(contact.getCountry(), contact.getSubdivisionCode(), new HashMap<>(), new HashMap<>(), excluded);
        }
        if (next != null) {
            offer(contact, next, CrmLeadAssignment.VIA_ROUTING, null, attempt);
            return;
        }
        // Lần gán đang chờ (nếu có, ví dụ giám đốc trả lead về khi nó còn PENDING) phải huỷ: nếu không người cũ vẫn bấm Nhận
        // được và job quá hạn sau đó chia lại lần nữa.
        assignmentRepository.findFirstByContactIdAndStatus(contact.getId(), CrmLeadAssignment.PENDING)
                .ifPresent(p -> assignmentRepository.decideIfPending(p.getId(), CrmLeadAssignment.CANCELLED, LocalDateTime.now(),
                        null, null, null));
        contact.setOwnerUserId(null);
        contact.setOwnerAssignedAt(null);
        contact.setAssignmentStatus("ESCALATED");
        contact.setAcceptExpiresAt(null);
        slaService.clearOn(contact);
        contactRepository.save(contact);
        auditService.record(CrmAuditService.ESCALATED, null, contact.getId(), null, Map.of("attempt", attempt - 1));
        notificationService.notifyAll(managers.of(contact.getCountry(), null), CrmNotificationService.LEAD_ESCALATED,
                contact.getId(), Map.of("country", String.valueOf(contact.getCountry())), escalateKey);
    }

    /** Lần gán PENDING của khách dành cho đúng người này; không phải của họ thì 404 để không lộ lead của người khác. */
    private CrmLeadAssignment pendingFor(Integer contactId, User actor) {
        requireEnabled();
        return assignmentRepository.findFirstByContactIdAndStatus(contactId, CrmLeadAssignment.PENDING)
                .filter(a -> a.getToUserId().equals(actor.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Lead này không còn chờ bạn nhận (đã được nhận, thu hồi hoặc quá hạn)"));
    }

    private CrmContact requireContact(Integer id) {
        return contactRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách " + id));
    }

    private void requireEnabled() {
        if (!config.enabled()) {
            throw new BusinessException("CRM_LEADS_DISABLED", "Chưa bật nhận/từ chối lead (APP_CRM_LEADS_ENABLED)");
        }
    }

    /**
     * Người nhận phải là sales đang hoạt động CÓ VÙNG ở nước của khách. Chuyển sang người ở nước khác chỉ HQ (admin) làm
     * được: giám đốc một nước không đẩy khách của nước mình sang nước khác.
     */
    private void requireValidTarget(CrmContact contact, Integer toUserId, CrmScope scope) {
        User target = userRepository.findById(toUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng " + toUserId));
        if (!CrmAccess.canOwn(target)) {
            throw new BusinessException("CRM_OWNER_INVALID", "Người phụ trách phải là sales hệ thống đang hoạt động");
        }
        boolean inCountry = target.getRoles().contains(UserRole.SYSTEM_ADMIN)
                || territoryRepository.existsByUserIdAndCountryAndRole(target.getId().longValue(), contact.getCountry(), SALES);
        if (!inCountry && !scope.admin()) {
            throw new ForbiddenException("Chỉ HQ mới chuyển lead sang người ở nước khác");
        }
    }

    private static LeadState state(CrmContact c) {
        return new LeadState(c.getId(), c.getOwnerUserId(), c.getAssignmentStatus(), c.getAcceptExpiresAt());
    }

    /** {@code Map.of} không nhận null; nhật ký chỉ cần bỏ khoá không có giá trị. */
    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1] != null) m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }
}
