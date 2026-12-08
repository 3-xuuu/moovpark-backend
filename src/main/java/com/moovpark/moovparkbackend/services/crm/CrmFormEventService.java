package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.CrmFormSubmission;
import com.moovpark.moovparkbackend.models.enums.CrmFormKind;
import com.moovpark.moovparkbackend.models.enums.CrmFormTicketStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Chế độ sự kiện của form CRM (Phase F2): cài đặt sự kiện, số chỗ, danh sách chờ, vé, huỷ và đôn người chờ.
 *
 * <p><b>Số chỗ.</b> Mọi thao tác đổi số người giữ chỗ (đăng ký, huỷ, đôn, đổi sức chứa) khoá dòng form
 * ({@code PESSIMISTIC_WRITE}) rồi ĐẾM LẠI số vé đang giữ chỗ. WHY không giữ một bộ đếm: sự kiện chỉ vài trăm chỗ, khoá chỉ
 * xếp hàng các lượt của MỘT form, còn bộ đếm sẽ lệch khi ai sửa tay hoặc một bước lỗi giữa chừng. Đếm lại dưới khoá thì luôn
 * đúng, và 20 người bấm cùng lúc cho 5 chỗ ra đúng 5 vé.</p>
 *
 * <p><b>Vé.</b> {@code ticket_token} 256 bit là bí mật của chủ vé (xem vé, huỷ, tải lịch), không bao giờ nằm trong QR hay
 * danh sách của staff. QR chỉ mang {@code ticket_code} ngắn: staff quét ở cửa cần đăng nhập, và mã ngắn không dùng được để
 * huỷ hay xem vé của người khác.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmFormEventService {

    private static final SecureRandom RANDOM = new SecureRandom();
    /** Bỏ 0/O/1/I để gõ tay ở cửa không nhầm. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_CAPACITY = 100_000;
    private static final int MAX_REMINDERS = 5;
    private static final int MIN_OFFSET_MIN = 5;
    private static final int MAX_OFFSET_MIN = 30 * 24 * 60;
    private static final int MAX_PROMOTE_PER_CALL = 1000;
    private static final Duration MAX_EVENT_LENGTH = Duration.ofDays(7);
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(5);
    private static final List<CrmFormTicketStatus> SEATED = List.of(CrmFormTicketStatus.REGISTERED, CrmFormTicketStatus.ATTENDED);
    private static final List<CrmFormTicketStatus> ACTIVE =
            List.of(CrmFormTicketStatus.REGISTERED, CrmFormTicketStatus.WAITLISTED, CrmFormTicketStatus.ATTENDED);

    private final CrmFormRepository forms;
    private final CrmFormSubmissionRepository submissions;
    private final CrmContactRepository contacts;
    private final CrmFormMailer mailer;
    private final CrmFormConfig config;
    private final CrmAuditService auditService;
    private final CrmQrRenderer qrRenderer;
    private final CrmMarkets markets;
    private final CrmContactService contactService;
    private final com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService deduplication;

    @PersistenceContext
    private EntityManager em;

    /**
     * Khoá dòng form rồi đọc lại từ DB. WHY đọc lại: truy vấn khoá không ghi đè thực thể đã nằm trong phiên, nên nếu giao dịch
     * này đã đọc form trước khi chờ được khoá thì sức chứa, trạng thái có thể cũ.
     */
    public CrmForm lock(Integer formId) {
        CrmForm form = forms.lockById(formId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy form " + formId));
        em.refresh(form);
        return form;
    }

    // ───────────────────────── cài đặt sự kiện ─────────────────────────

    /**
     * Cài đặt sự kiện staff gửi lên. null = giữ nguyên. Muốn gỡ giờ kết thúc hoặc sức chứa thì nêu tên ở {@code clear}
     * ({@code endsAt}, {@code capacity}), vì null trong JSON không phân biệt được "không gửi" với "xoá".
     */
    public record EventSettings(OffsetDateTime startsAt, OffsetDateTime endsAt, String timezone, String location,
                                String onlineUrl, Integer capacity, Boolean waitlistEnabled, List<Integer> reminderOffsetsMin,
                                List<String> clear) {
    }

    public record EventView(OffsetDateTime startsAt, OffsetDateTime endsAt, String timezone, String location, String onlineUrl,
                            Integer capacity, boolean waitlistEnabled, List<Integer> reminderOffsetsMin, long registered,
                            long waitlisted, long attended) {
    }

    /** Dạng xem cho staff. Form thường trả null. */
    @Transactional(readOnly = true)
    public EventView view(CrmForm f) {
        if (f.getKind() != CrmFormKind.EVENT) return null;
        long attended = submissions.countByFormIdAndStatus(f.getId(), CrmFormTicketStatus.ATTENDED);
        long registered = submissions.countByFormIdAndStatus(f.getId(), CrmFormTicketStatus.REGISTERED) + attended;
        return new EventView(f.getEventStartsAt(), f.getEventEndsAt(), f.getEventTimezone(), f.getEventLocation(),
                f.getEventOnlineUrl(), f.getCapacity(), f.isWaitlistEnabled(), parseOffsets(f.getReminderOffsetsMin()), registered,
                submissions.countByFormIdAndStatus(f.getId(), CrmFormTicketStatus.WAITLISTED), attended);
    }

    /** Mặc định cho form sự kiện mới: 18:00 giờ địa phương của nước mặc định, 7 ngày nữa, kéo dài 2 giờ. */
    void applyDefaults(CrmForm form) {
        if (form.getEventTimezone() == null) {
            String cc = form.getDefaultCountry() != null ? form.getDefaultCountry() : markets.defaultCountry();
            form.setEventTimezone(markets.forCountry(cc).calendar().zone().getId());
        }
        if (form.getEventStartsAt() == null) {
            ZoneId zone = ZoneId.of(form.getEventTimezone());
            OffsetDateTime start = OffsetDateTime.now(zone).plusDays(7).withHour(18).withMinute(0).withSecond(0).withNano(0);
            form.setEventStartsAt(start);
            form.setEventEndsAt(start.plusHours(2));
        }
    }

    @Transactional
    public void saveSettings(Integer formId, EventSettings s, Integer actorUserId) {
        requireEvents();
        CrmForm form = lock(formId);
        if (form.getKind() != CrmFormKind.EVENT) throw new BusinessException("CRM_FORM_NOT_EVENT", "Form này không phải form sự kiện");
        Integer oldCapacity = form.getCapacity();

        if (s.timezone() != null) {
            try {
                form.setEventTimezone(ZoneId.of(s.timezone().trim()).getId());
            } catch (RuntimeException bad) {
                throw new BusinessException("CRM_FORM_EVENT_TZ_INVALID", "Múi giờ không hợp lệ: " + s.timezone());
            }
        }
        if (s.startsAt() != null) form.setEventStartsAt(s.startsAt());
        if (s.endsAt() != null) form.setEventEndsAt(s.endsAt());
        if (s.clear() != null && s.clear().contains("endsAt")) form.setEventEndsAt(null);
        if (form.getEventStartsAt() == null) throw new BusinessException("CRM_FORM_EVENT_TIME_INVALID", "Cần giờ bắt đầu sự kiện");
        if (form.getEventEndsAt() != null) {
            if (!form.getEventEndsAt().isAfter(form.getEventStartsAt())) {
                throw new BusinessException("CRM_FORM_EVENT_TIME_INVALID", "Giờ kết thúc phải sau giờ bắt đầu");
            }
            if (Duration.between(form.getEventStartsAt(), form.getEventEndsAt()).compareTo(MAX_EVENT_LENGTH) > 0) {
                throw new BusinessException("CRM_FORM_EVENT_TIME_INVALID", "Sự kiện dài tối đa 7 ngày");
            }
        }
        if (s.location() != null) form.setEventLocation(blankToNull(cut(s.location().trim(), 300)));
        if (s.onlineUrl() != null) form.setEventOnlineUrl(validHttps(s.onlineUrl()));
        if (s.capacity() != null) {
            if (s.capacity() < 1 || s.capacity() > MAX_CAPACITY) {
                throw new BusinessException("CRM_FORM_CAPACITY_INVALID", "Số chỗ từ 1 đến " + MAX_CAPACITY);
            }
            form.setCapacity(s.capacity());
        }
        if (s.clear() != null && s.clear().contains("capacity")) form.setCapacity(null);
        if (s.waitlistEnabled() != null) form.setWaitlistEnabled(s.waitlistEnabled());
        if (s.reminderOffsetsMin() != null) form.setReminderOffsetsMin(formatOffsets(s.reminderOffsetsMin()));
        if (form.getEventLocation() == null && form.getEventOnlineUrl() == null) {
            throw new BusinessException("CRM_FORM_EVENT_PLACE_INVALID", "Cần địa điểm hoặc link tham dự online");
        }
        form.setUpdatedBy(actorUserId);
        forms.save(form);

        // Tăng hoặc gỡ sức chứa thì đôn ngay người đang chờ; giảm sức chứa không đuổi ai đã có chỗ.
        boolean more = form.getCapacity() == null ? oldCapacity != null : oldCapacity != null && form.getCapacity() > oldCapacity;
        if (more) promoteWhileRoom(form);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null, Map.of("formId", formId, "op", "EVENT_SETTINGS"));
    }

    // ───────────────────────── đăng ký ─────────────────────────

    /** Sự kiện đã diễn ra xong: không nhận đăng ký nữa. Không có giờ kết thúc thì tính tới giờ bắt đầu. */
    public boolean ended(CrmForm form) {
        OffsetDateTime end = form.getEventEndsAt() != null ? form.getEventEndsAt() : form.getEventStartsAt();
        return end != null && !OffsetDateTime.now().isBefore(end);
    }

    public long seatsTaken(CrmForm form) {
        return submissions.countByFormIdAndStatusIn(form.getId(), SEATED);
    }

    /** Còn chỗ cho người mới: chưa đủ sức chứa VÀ không còn ai đang chờ (người chờ lâu hơn được ưu tiên). */
    public boolean hasRoom(CrmForm form) {
        if (form.getCapacity() == null) return true;
        return seatsTaken(form) < form.getCapacity()
                && submissions.countByFormIdAndStatus(form.getId(), CrmFormTicketStatus.WAITLISTED) == 0;
    }

    /** Trạng thái chỗ cho trang công khai: OPEN, WAITLIST hoặc FULL. */
    public String seatState(CrmForm form) {
        if (hasRoom(form)) return "OPEN";
        return form.isWaitlistEnabled() ? "WAITLIST" : "FULL";
    }

    /** Số chỗ còn trống để hiện "còn N chỗ"; null khi không giới hạn. */
    public Long seatsLeft(CrmForm form) {
        if (form.getCapacity() == null) return null;
        return Math.max(0, form.getCapacity() - seatsTaken(form));
    }

    /** Gọi dưới khoá form, TRƯỚC khi tạo khách: hết chỗ và không có danh sách chờ thì từ chối sớm để không đẻ khách rác. */
    public void requireSeatOrWaitlist(CrmForm form) {
        if (!hasRoom(form) && !form.isWaitlistEnabled()) {
            throw new ConflictException("CRM_FORM_FULL", "Sự kiện đã hết chỗ");
        }
    }

    /** Vé đang hiệu lực của khách trong form này (nếu có). */
    public java.util.Optional<CrmFormSubmission> activeTicket(Integer formId, Integer contactId) {
        return submissions.findFirstByFormIdAndContactIdAndStatusIn(formId, contactId, ACTIVE);
    }

    /** Điền trạng thái, token và mã ngắn vào một lượt đăng ký mới. Gọi dưới khoá form. */
    public void issue(CrmForm form, CrmFormSubmission.CrmFormSubmissionBuilder b) {
        b.status(hasRoom(form) ? CrmFormTicketStatus.REGISTERED : CrmFormTicketStatus.WAITLISTED)
                .ticketToken(newToken()).ticketCode(newCode(form.getId()));
    }

    // ───────────────────────── huỷ, đôn ─────────────────────────

    /** Chủ vé tự huỷ bằng token. Gọi lại khi đã huỷ vẫn trả thành công. */
    @Transactional
    public TicketView cancelByToken(String token) {
        CrmFormSubmission sub = byToken(token);
        // WHY chặn sau khi sự kiện kết thúc: trang vé đã ẩn nút (canCancel=false); huỷ muộn sẽ xoá người vắng khỏi danh sách "vắng mặt".
        CrmForm form = forms.findById(sub.getFormId()).orElseThrow(() -> new ResourceNotFoundException("Vé không tồn tại"));
        if (sub.getStatus() != CrmFormTicketStatus.CANCELLED && ended(form)) {
            throw new ConflictException("CRM_TICKET_EVENT_ENDED", "Sự kiện đã kết thúc, không huỷ được nữa");
        }
        cancel(sub.getId(), "SELF", null);
        return ticket(token);
    }

    /** Staff huỷ vé. */
    @Transactional
    public void cancelByStaff(Integer formId, Long submissionId, Integer actorUserId) {
        requireEvents();
        CrmFormSubmission sub = submissions.findById(submissionId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!sub.getFormId().equals(formId)) throw new ResourceNotFoundException("Không tìm thấy vé");
        cancel(submissionId, "STAFF", actorUserId);
    }

    private void cancel(Long submissionId, String by, Integer actorUserId) {
        requireEvents();
        CrmFormSubmission first = submissions.findById(submissionId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        // Khoá form trước rồi đọc lại vé: hai người cùng huỷ hoặc huỷ cùng lúc có người đăng ký không đè nhau.
        CrmForm form = lock(first.getFormId());
        CrmFormSubmission sub = submissions.findById(submissionId).orElseThrow();
        em.refresh(sub);
        if (sub.getStatus() == null) throw new ResourceNotFoundException("Không tìm thấy vé");
        if (sub.getStatus() == CrmFormTicketStatus.CANCELLED) return;
        if (sub.getStatus() == CrmFormTicketStatus.ATTENDED) {
            throw new ConflictException("CRM_TICKET_ATTENDED", "Vé đã check-in, không huỷ được. Bỏ check-in trước nếu nhầm");
        }
        boolean heldSeat = sub.getStatus().holdsSeat();
        sub.setStatus(CrmFormTicketStatus.CANCELLED);
        sub.setCancelledAt(LocalDateTime.now());
        sub.setCancelledBy(by);
        submissions.save(sub);
        contacts.findById(sub.getContactId()).ifPresent(c -> mailer.send(CrmFormMailer.Kind.CANCELLED, snapshot(form, sub, c)));
        if (heldSeat) promoteWhileRoom(form);
        if (actorUserId != null) {
            auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, sub.getContactId(), null,
                    Map.of("formId", form.getId(), "op", "TICKET_CANCEL", "submissionId", sub.getId()));
        }
    }

    /** Đôn người chờ lâu nhất lên cho tới khi hết chỗ trống hoặc hết người chờ. Gọi dưới khoá form. */
    void promoteWhileRoom(CrmForm form) {
        if (ended(form)) return;
        for (int i = 0; i < MAX_PROMOTE_PER_CALL; i++) {
            if (form.getCapacity() != null && seatsTaken(form) >= form.getCapacity()) return;
            List<CrmFormSubmission> next = submissions.findByFormIdAndStatusOrderBySubmittedAtAscIdAsc(
                    form.getId(), CrmFormTicketStatus.WAITLISTED, PageRequest.of(0, 1));
            if (next.isEmpty()) return;
            promote(form, next.get(0));
        }
    }

    /** Đôn người chờ ở các form vừa có chỗ trống (gọi sau khi xoá GDPR huỷ vé). */
    @Transactional
    public void promoteForms(List<Integer> formIds) {
        if (!config.eventsEnabled()) return;
        for (Integer id : formIds) {
            promoteWhileRoom(lock(id));
        }
    }

    private void promote(CrmForm form, CrmFormSubmission sub) {
        sub.setStatus(CrmFormTicketStatus.REGISTERED);
        sub.setPromotedAt(LocalDateTime.now());
        submissions.save(sub);
        contacts.findById(sub.getContactId()).ifPresent(c -> mailer.send(CrmFormMailer.Kind.PROMOTED, snapshot(form, sub, c)));
    }

    /** Staff đôn tay một người chờ lên, kể cả khi hết chỗ (staff quyết định, ví dụ thêm ghế). */
    @Transactional
    public void promoteByStaff(Integer formId, Long submissionId, Integer actorUserId) {
        requireEvents();
        CrmForm form = lock(formId);
        CrmFormSubmission sub = submissions.findById(submissionId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!sub.getFormId().equals(formId) || sub.getStatus() == null) throw new ResourceNotFoundException("Không tìm thấy vé");
        if (sub.getStatus() != CrmFormTicketStatus.WAITLISTED) {
            throw new ConflictException("CRM_TICKET_NOT_WAITING", "Chỉ đôn được vé đang chờ");
        }
        promote(form, sub);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, sub.getContactId(), null,
                Map.of("formId", formId, "op", "TICKET_PROMOTE", "submissionId", submissionId));
    }

    /** Gửi lại thư vé. Chặn gửi dồn: một vé nhận tối đa một thư mỗi 5 phút dù staff bấm nhiều lần. */
    @Transactional
    public void resend(Integer formId, Long submissionId, Integer actorUserId) {
        requireEvents();
        CrmForm form = forms.findById(formId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy form"));
        CrmFormSubmission sub = submissions.findById(submissionId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!sub.getFormId().equals(formId) || sub.getStatus() == null) throw new ResourceNotFoundException("Không tìm thấy vé");
        if (sub.getStatus() == CrmFormTicketStatus.CANCELLED) throw new ConflictException("CRM_TICKET_CANCELLED", "Vé đã huỷ");
        CrmContact contact = contacts.findById(sub.getContactId()).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách"));
        if (!CrmMessageService.hasDeliverableEmail(contact)) {
            throw new BusinessException("CRM_TICKET_NO_EMAIL", "Khách này không có email để gửi vé");
        }
        var claim = deduplication.claim("crm_form_ticket_resend", RESEND_COOLDOWN, String.valueOf(submissionId), "staff");
        if (!claim.accepted()) throw new ConflictException("CRM_TICKET_RESEND_COOLDOWN", "Vừa gửi lại vé gần đây, đợi vài phút");
        mailer.send(sub.getStatus() == CrmFormTicketStatus.WAITLISTED ? CrmFormMailer.Kind.WAITLISTED : CrmFormMailer.Kind.REGISTERED,
                snapshot(form, sub, contact));
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, sub.getContactId(), null,
                Map.of("formId", formId, "op", "TICKET_RESEND", "submissionId", submissionId));
    }

    /** Hạn mức gửi lại vé khi người ngoài điền lại form bằng email đã có vé: một thư mỗi vé mỗi 5 phút. */
    public boolean claimPublicResend(Long submissionId) {
        return deduplication.claim("crm_form_ticket_resend_public", RESEND_COOLDOWN, String.valueOf(submissionId), "public").accepted();
    }

    // ───────────────────────── check-in ─────────────────────────

    /** Điều staff ở cửa thấy: chỉ tên, trung tâm và trạng thái; không email, SĐT hay câu trả lời. */
    public record CheckInResult(Long submissionId, String status, boolean alreadyCheckedIn, String name, String center,
                                LocalDateTime checkedInAt) {
    }

    /**
     * Check-in bằng mã ngắn (gõ tay hoặc quét QR) hoặc token đầy đủ. Quét lại vẫn trả 200 kèm {@code alreadyCheckedIn}
     * (người quét hai lần không bị báo lỗi); vé đang chờ hoặc đã huỷ thì 409.
     *
     * <p>WHY khoá form dù check-in không đổi số chỗ: huỷ vé và check-in cùng một vé cùng lúc không được cùng thắng.</p>
     */
    @Transactional
    public CheckInResult checkIn(Integer formId, String rawCode, Integer actorUserId) {
        requireEvents();
        CrmForm form = lock(formId);
        if (form.getKind() != CrmFormKind.EVENT) throw new ResourceNotFoundException("Form này không phải form sự kiện");
        String code = normalizeCode(rawCode);
        if (code.isEmpty() || code.length() > 80) throw new ResourceNotFoundException("Không tìm thấy vé");
        // Token đầy đủ dài 64 ký tự hex; mã ngắn 8 ký tự. normalizeCode chuyển chữ hoa nên so token theo chữ thường.
        CrmFormSubmission sub = (code.length() == 64
                ? submissions.findByTicketToken(code.toLowerCase(Locale.ROOT))
                : submissions.findByFormIdAndTicketCode(formId, code))
                .filter(s -> s.getFormId().equals(formId)).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        em.refresh(sub);
        CrmFormTicketStatus st = sub.getStatus();
        if (st == null) throw new ResourceNotFoundException("Không tìm thấy vé");
        if (st == CrmFormTicketStatus.CANCELLED) throw new ConflictException("CRM_TICKET_CANCELLED", "Vé này đã huỷ");
        if (st == CrmFormTicketStatus.WAITLISTED) throw new ConflictException("CRM_TICKET_WAITLISTED", "Người này đang trong danh sách chờ, chưa có chỗ");
        boolean already = st == CrmFormTicketStatus.ATTENDED;
        if (!already) {
            sub.setStatus(CrmFormTicketStatus.ATTENDED);
            sub.setCheckedInAt(LocalDateTime.now());
            sub.setCheckedInBy(actorUserId);
            submissions.save(sub);
        }
        return checkInResult(sub, already);
    }

    /** Bỏ check-in (quét nhầm vé). Chỉ vé đang ATTENDED. */
    @Transactional
    public CheckInResult undoCheckIn(Integer formId, Long submissionId, Integer actorUserId) {
        requireEvents();
        lock(formId);
        CrmFormSubmission sub = submissions.findById(submissionId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vé"));
        if (!sub.getFormId().equals(formId)) throw new ResourceNotFoundException("Không tìm thấy vé");
        em.refresh(sub);
        if (sub.getStatus() != CrmFormTicketStatus.ATTENDED) throw new ConflictException("CRM_TICKET_NOT_CHECKED_IN", "Vé chưa check-in");
        sub.setStatus(CrmFormTicketStatus.REGISTERED);
        sub.setCheckedInAt(null);
        sub.setCheckedInBy(null);
        submissions.save(sub);
        return checkInResult(sub, false);
    }

    private CheckInResult checkInResult(CrmFormSubmission sub, boolean already) {
        CrmContact c = contacts.findById(sub.getContactId()).orElse(null);
        return new CheckInResult(sub.getId(), sub.getStatus().name(), already, c == null ? null : c.getContactName(),
                c == null ? null : c.getCenterName(), sub.getCheckedInAt());
    }

    /**
     * Sau sự kiện: gắn tag {@code form-<slug>-attended} cho người đã check-in và {@code form-<slug>-no-show} cho người có chỗ
     * mà không đến, để chạy chiến dịch hoặc chuỗi chăm sóc theo từng nhóm. Chạy lại an toàn (tag đã có thì bỏ qua).
     *
     * <p>WHY cắt phần slug ở 48 ký tự: tag tối đa 60 ký tự; cắt cả chuỗi sau khi nối hậu tố sẽ làm hai tag trùng nhau với slug dài.</p>
     */
    @Transactional
    public AttendanceTags tagAttendance(Integer formId, Integer actorUserId) {
        requireEvents();
        CrmForm form = lock(formId);
        if (form.getKind() != CrmFormKind.EVENT) throw new BusinessException("CRM_FORM_NOT_EVENT", "Form này không phải form sự kiện");
        if (OffsetDateTime.now().isBefore(form.getEventStartsAt())) {
            throw new BusinessException("CRM_FORM_EVENT_NOT_STARTED", "Sự kiện chưa bắt đầu, chưa gắn được tag đi/vắng");
        }
        String base = cut("form-" + form.getSlug(), 48);
        String attendedTag = base + "-attended";
        String noShowTag = base + "-no-show";
        int attended = tagAll(submissions.contactIdsByStatus(formId, CrmFormTicketStatus.ATTENDED), attendedTag);
        int noShow = tagAll(submissions.contactIdsByStatus(formId, CrmFormTicketStatus.REGISTERED), noShowTag);
        auditService.record(CrmAuditService.FORM_CHANGED, actorUserId, null, null,
                Map.of("formId", formId, "op", "ATTENDANCE_TAGS", "attended", attended, "noShow", noShow));
        return new AttendanceTags(attendedTag, attended, noShowTag, noShow);
    }

    public record AttendanceTags(String attendedTag, int attended, String noShowTag, int noShow) {
    }

    private int tagAll(List<Integer> contactIds, String tag) {
        int done = 0;
        for (int i = 0; i < contactIds.size(); i += 500) {
            List<Integer> chunk = contactIds.subList(i, Math.min(contactIds.size(), i + 500));
            done += contactService.bulkTags(chunk, Set.of(tag), Set.of());
        }
        return done;
    }

    // ───────────────────────── vé công khai ─────────────────────────

    /** Điều chủ vé thấy trên trang vé. {@code onlineUrl} chỉ có khi đã giữ được chỗ. */
    public record TicketView(String formTitle, String slug, String locale, String status, String code, String name,
                             OffsetDateTime startsAt, OffsetDateTime endsAt, String timezone, String location, String onlineUrl,
                             String googleCalendarUrl, boolean canCancel, boolean eventEnded, CrmFormTheme.Theme theme) {
    }

    @Transactional(readOnly = true)
    public TicketView ticket(String token) {
        CrmFormSubmission sub = byToken(token);
        CrmForm form = forms.findById(sub.getFormId()).orElseThrow(() -> new ResourceNotFoundException("Vé không tồn tại"));
        String name = contacts.findById(sub.getContactId()).map(CrmContact::getContactName).orElse(null);
        CrmFormTicketStatus st = sub.getStatus();
        boolean seated = st.holdsSeat();
        boolean ended = ended(form);
        String cal = seated ? CrmIcsBuilder.googleCalendarUrl(form.getTitle(), null, form.getEventLocation(), form.getEventStartsAt(),
                form.getEventEndsAt()) : null;
        return new TicketView(form.getTitle(), form.getSlug(), form.getLocale(), st.name(),
                st == CrmFormTicketStatus.CANCELLED ? null : sub.getTicketCode(), name, form.getEventStartsAt(), form.getEventEndsAt(),
                form.getEventTimezone(), form.getEventLocation(), seated ? form.getEventOnlineUrl() : null, cal,
                (st == CrmFormTicketStatus.REGISTERED || st == CrmFormTicketStatus.WAITLISTED) && !ended, ended, CrmFormTheme.of(form));
    }

    @Transactional(readOnly = true)
    public byte[] ics(String token) {
        CrmFormSubmission sub = byToken(token);
        if (!sub.getStatus().holdsSeat()) throw new ResourceNotFoundException("Vé không có lịch");
        CrmForm form = forms.findById(sub.getFormId()).orElseThrow(() -> new ResourceNotFoundException("Vé không tồn tại"));
        return CrmIcsBuilder.build("crm-form-" + form.getId() + "-" + sub.getId() + "@moovpark.com", form.getTitle(), null,
                form.getEventLocation(), form.getEventStartsAt(), form.getEventEndsAt(), mailer.ticketUrl(form.getSlug(), token),
                OffsetDateTime.now(ZoneOffset.UTC));
    }

    /** QR của vé: chỉ mang mã ngắn (xem ghi chú ở đầu lớp). Chỉ vé đã giữ được chỗ mới có QR. */
    @Transactional(readOnly = true)
    public byte[] qr(String token, int size) {
        CrmFormSubmission sub = byToken(token);
        if (!sub.getStatus().holdsSeat()) throw new ResourceNotFoundException("Vé không có mã QR");
        return qrRenderer.png(sub.getTicketCode(), size);
    }

    private CrmFormSubmission byToken(String token) {
        requireEvents();
        if (token == null || token.length() != 64) throw new ResourceNotFoundException("Vé không tồn tại");
        CrmFormSubmission sub = submissions.findByTicketToken(token).orElseThrow(() -> new ResourceNotFoundException("Vé không tồn tại"));
        if (sub.getStatus() == null) throw new ResourceNotFoundException("Vé không tồn tại");
        return sub;
    }

    // ───────────────────────── thư ─────────────────────────

    /** Ảnh chụp dữ liệu cho thư (dựng lúc còn trong giao dịch). Email null khi khách chỉ có SĐT. */
    public CrmFormMailer.Ticket snapshot(CrmForm form, CrmFormSubmission sub, CrmContact contact) {
        String email = CrmMessageService.hasDeliverableEmail(contact) ? contact.getEmail() : null;
        return new CrmFormMailer.Ticket(form.getId(), form.getSlug(), form.getTitle(), form.getLocale(), form.getEventStartsAt(),
                form.getEventEndsAt(), form.getEventTimezone(), form.getEventLocation(), form.getEventOnlineUrl(), sub.getId(),
                sub.getTicketToken(), sub.getTicketCode(), email, contact.getContactName(), CrmFormTheme.of(form));
    }

    // ───────────────────────── nội bộ ─────────────────────────

    private void requireEvents() {
        if (!config.eventsEnabled()) throw new ResourceNotFoundException("Tính năng sự kiện chưa bật");
    }

    private String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /** Mã ngắn duy nhất trong form. Gọi dưới khoá form nên kiểm tồn tại rồi dùng là an toàn; chỉ mục unique là lưới cuối. */
    private String newCode(Integer formId) {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            String code = sb.toString();
            if (!submissions.existsByFormIdAndTicketCode(formId, code)) return code;
        }
        throw new IllegalStateException("Không tạo được mã vé duy nhất");
    }

    /** Chuẩn hoá mã staff gõ hoặc quét: bỏ khoảng trắng và gạch, chữ hoa. */
    public static String normalizeCode(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    static List<Integer> parseOffsets(String csv) {
        List<Integer> out = new ArrayList<>();
        if (csv == null || csv.isBlank()) return out;
        for (String part : csv.split(",")) {
            try {
                out.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
                // Giá trị hỏng trong DB: bỏ qua thay vì làm hỏng cả form.
            }
        }
        return out;
    }

    static String formatOffsets(List<Integer> offsets) {
        Set<Integer> set = new TreeSet<>(java.util.Comparator.reverseOrder());
        for (Integer o : new LinkedHashSet<>(offsets)) {
            if (o == null || o < MIN_OFFSET_MIN || o > MAX_OFFSET_MIN) {
                throw new BusinessException("CRM_FORM_REMINDER_INVALID", "Mốc nhắc từ " + MIN_OFFSET_MIN + " phút đến 30 ngày trước giờ bắt đầu");
            }
            set.add(o);
        }
        if (set.size() > MAX_REMINDERS) throw new BusinessException("CRM_FORM_REMINDER_INVALID", "Tối đa " + MAX_REMINDERS + " mốc nhắc");
        return String.join(",", set.stream().map(String::valueOf).toList());
    }

    private static String validHttps(String raw) {
        String url = raw.trim();
        if (url.isEmpty()) return null;
        try {
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || url.length() > 500) throw new IllegalArgumentException();
            return url;
        } catch (IllegalArgumentException bad) {
            throw new BusinessException("CRM_FORM_EVENT_URL_INVALID", "Link online phải là https hợp lệ, tối đa 500 ký tự");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
