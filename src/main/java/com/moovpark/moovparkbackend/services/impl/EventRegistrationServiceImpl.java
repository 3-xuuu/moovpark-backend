package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.PublicTicketView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.QRCodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventRegistrationServiceImpl implements EventRegistrationService {

    private static final int MAX_TICKET_CODE_RETRIES = 10;
    private static final DateTimeFormatter EVENT_DATE_FMT =
            DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy 'luc' HH:mm", new Locale("vi", "VN"));

    private final EventRegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final PartnerRepository partnerRepository;
    private final PartnerScopeResolver partnerScopeResolver;
    private final QRCodeService qrCodeService;
    private final EmailService emailService;

    /**
     * Base domain de build link "View Ticket" trong email.
     * Pattern: {@code {scheme}://{slug}.{base-domain}/events/{eventId}/ticket/{ticketCode}}.
     * Trung config voi GuestOrderServiceImpl → khong duplicate setting.
     */
    @Value("${app.tenant.base-domain}")
    private String tenantBaseDomain;

    @Value("${app.tenant.scheme:https}")
    private String tenantScheme;

    @Override
    @Transactional
    public EventRegistration submitRegistration(EventRegistration request) {
        // ===== Resolve Event de lay partner_id va validate ton tai =====
        Event event = eventRepository.findById(request.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Event not found: " + request.getEventId()));

        if (!event.isActive()) {
            throw new IllegalStateException("Event is no longer accepting registrations");
        }

        // ===== Validate input — KHONG TRUST client =====
        validateName(request.getCustomerName());
        validatePhone(request.getCustomerPhone());
        int numPeople = clampPeople(request.getNumberOfPeople());

        // WHY soft capacity check? Khong block visitor submit khi gan day —
        // admin se quyet dinh approve hay reject. Avoid losing potential customer.
        // Tuy nhien, neu vuot quá nhieu (>120% capacity) thi block: dau hieu spam.
        if (event.getCapacity() != null) {
            int currentConfirmed = event.getCurrentBookings() == null ? 0 : event.getCurrentBookings();
            if (currentConfirmed + numPeople > event.getCapacity() * 1.5) {
                throw new IllegalStateException("Event is significantly over-subscribed");
            }
        }

        // ===== Build entity (sanitized + force fields) =====
        EventRegistration entity = new EventRegistration();
        entity.setEventId(event.getId());
        entity.setPartnerId(event.getPartnerId()); // denormalize
        entity.setCustomerName(trimMax(request.getCustomerName(), 255));
        entity.setCustomerPhone(trimMax(request.getCustomerPhone(), 50));
        entity.setCustomerEmail(trimMax(request.getCustomerEmail(), 255));
        entity.setNumberOfPeople(numPeople);
        entity.setNotes(trimMax(request.getNotes(), 1000));
        entity.setStatus("PENDING"); // FORCE — visitor khong the cheat
        entity.setRejectionReason(null);

        return registrationRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRegistration> getPartnerRegistrations(Integer partnerId, String status) {
        // Resolve scope: COMPLEX/CENTER → self + children; PARTNER → self.
        List<Integer> scope = partnerScopeResolver.resolve(partnerId);

        if (status == null || status.isBlank()) {
            return registrationRepository.findByPartnerIdInOrderByCreatedAtDesc(scope);
        }
        return registrationRepository.findByPartnerIdInAndStatusOrderByCreatedAtDesc(scope, status);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventRegistration> pagePartnerRegistrations(
            Integer partnerId, String status, String search, Pageable pageable) {
        List<Integer> scope = partnerScopeResolver.resolve(partnerId);
        String normalizedStatus = (status == null) ? "" : status.trim();
        String normalizedSearch = (search == null) ? "" : search.trim();
        return registrationRepository.pageByPartnerScope(scope, normalizedStatus, normalizedSearch, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRegistration> getEventRegistrations(Integer eventId) {
        return registrationRepository.findByEventIdOrderByCreatedAtDesc(eventId);
    }

    /**
     * Approve registration — atomic 4 buoc:
     *   1) Validate state PENDING + capacity.
     *   2) Sinh ticketCode unique + QR base64.
     *   3) Set CONFIRMED, tang Event.currentBookings.
     *   4) Async send email kem link xem ve. Fail email khong rollback transaction.
     *
     * WHY sinh ticketCode trong @Transactional?
     *   → Atomic voi status change. Neu sau commit moi sinh, race condition:
     *     admin click 2 lan → 2 ticket code, drift counter.
     */
    @Override
    @Transactional
    public EventRegistration approveRegistration(Integer registrationId,
            com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest request) {
        EventRegistration reg = findRegistration(registrationId);

        if (!reg.isPending()) {
            throw new IllegalStateException(
                    "Only PENDING registrations can be approved. Current status: " + reg.getStatus());
        }

        Event event = eventRepository.findById(reg.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        // WHY chan approve neu event da het han? Tao ticket cho event hom qua → vo nghia,
        // khach se bi check-in fail. Bao admin verify lai (vd doi endDate hoac reject).
        if (event.isExpired()) {
            throw new BusinessException(
                    "Cannot approve registration for an expired event (ended on "
                            + event.getEndDate().toLocalDate() + "). "
                            + "Extend the event end date or reject this registration.");
        }

        // Hard capacity check tai approve time — admin can hieu ro neu over-book.
        if (event.getCapacity() != null) {
            int newCount = (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                    + reg.getNumberOfPeople();
            if (newCount > event.getCapacity()) {
                throw new IllegalStateException(
                        "Approving would exceed capacity (" + newCount + "/" + event.getCapacity()
                                + "). Reject some pending registrations or increase capacity first.");
            }
        }

        // ===== Sinh ticket code + QR =====
        String ticketCode = generateUniqueTicketCode(reg.getEventId());
        String qrData = qrCodeService.generateQrCode(ticketCode);

        // ===== Atomic: update status + sinh ma + tang counter + snapshot revenue =====
        reg.setStatus("CONFIRMED");
        reg.setRejectionReason(null);
        reg.setTicketCode(ticketCode);
        reg.setQrCodeData(qrData);

        // WHY snapshot amount + confirmed_at o day:
        //   1. Revenue accounting yeu cau historical price (admin doi gia event sau
        //      khong duoc anh huong revenue da confirmed).
        //   2. confirmed_at = revenue recognition timestamp, dung de filter window
        //      o /statistics/center/revenue (consistent voi Invoice flow).
        //   3. Event chua dat price (event.price == null) → amount = null, BE
        //      Statistics treat as 0 → khong inflate doanh thu.
        java.math.BigDecimal unitPrice = event.getPrice();
        if (unitPrice != null && unitPrice.compareTo(java.math.BigDecimal.ZERO) > 0) {
            int people = reg.getNumberOfPeople() != null ? reg.getNumberOfPeople() : 1;
            reg.setAmount(unitPrice.multiply(java.math.BigDecimal.valueOf(people)));
        }
        reg.setConfirmedAt(java.time.LocalDateTime.now());

        if (Boolean.TRUE.equals(request.invoiceRequested())) {
            reg.setInvoiceRequested(true);
            reg.setCompanyName(request.companyName());
            reg.setTaxCode(request.taxCode());
            reg.setInvoiceAddress(request.invoiceAddress());
            reg.setInvoiceEmail(request.invoiceEmail());
        }

        EventRegistration saved = registrationRepository.save(reg);

        event.setCurrentBookings(
                (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                        + reg.getNumberOfPeople());
        eventRepository.save(event);

        // ===== Send email (side-effect, KHONG block transaction) =====
        if (saved.getCustomerEmail() != null && !saved.getCustomerEmail().isBlank()) {
            sendTicketEmail(saved, event);
        } else {
            log.info("Registration {} has no email — skip email step", saved.getId());
        }

        log.info("Approved event registration {} → ticket {}", saved.getId(), ticketCode);
        return saved;
    }

    @Override
    @Transactional
    public EventRegistration rejectRegistration(Integer registrationId, String reason) {
        EventRegistration reg = findRegistration(registrationId);

        if (reg.isConfirmed()) {
            throw new IllegalStateException(
                    "Cannot reject a CONFIRMED registration. Use cancel instead.");
        }

        reg.setStatus("REJECTED");
        reg.setRejectionReason(trimMax(reason, 500));
        return registrationRepository.save(reg);
    }

    @Override
    @Transactional
    public EventRegistration cancelRegistration(Integer registrationId) {
        EventRegistration reg = findRegistration(registrationId);
        boolean wasConfirmed = reg.isConfirmed();

        reg.setStatus("CANCELLED");
        EventRegistration saved = registrationRepository.save(reg);

        // Decrement counter chi khi truoc do la CONFIRMED (avoid double-decrement
        // neu admin click cancel 2 lan).
        if (wasConfirmed) {
            Event event = eventRepository.findById(reg.getEventId()).orElse(null);
            if (event != null) {
                int decremented = (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                        - reg.getNumberOfPeople();
                event.setCurrentBookings(Math.max(0, decremented)); // floor 0 phong defensive
                eventRepository.save(event);
            }
        }

        return saved;
    }

    @Override
    @Transactional
    public void resendTicketEmail(Integer registrationId) {
        EventRegistration reg = findRegistration(registrationId);

        if (!reg.isConfirmed()) {
            throw new BusinessException(
                    "Can only resend ticket email for CONFIRMED registrations. Current status: " + reg.getStatus());
        }
        if (reg.getTicketCode() == null) {
            // Edge case: legacy data approved truoc khi them ticketCode → sinh moi.
            String ticketCode = generateUniqueTicketCode(reg.getEventId());
            reg.setTicketCode(ticketCode);
            reg.setQrCodeData(qrCodeService.generateQrCode(ticketCode));
            registrationRepository.save(reg);
            log.info("Backfilled ticketCode {} for legacy registration {}", ticketCode, reg.getId());
        }
        if (reg.getCustomerEmail() == null || reg.getCustomerEmail().isBlank()) {
            throw new BusinessException("Registration " + reg.getId() + " has no customer email.");
        }

        Event event = eventRepository.findById(reg.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        sendTicketEmail(reg, event);

        log.info("Resent ticket email for registration {} to {}", reg.getId(), reg.getCustomerEmail());
    }

    /**
     * Public — render trang ticket cho khach. Khong tra qrCodeData neu CANCELLED/REJECTED
     * (de tiet kiem payload + tranh confusion neu khach mo lai link cu).
     */
    @Override
    @Transactional(readOnly = true)
    public PublicTicketView getPublicTicket(String ticketCode) {
        EventRegistration reg = registrationRepository.findByTicketCode(ticketCode)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketCode));

        // WHY chi cho xem CONFIRMED? Tranh khach thay QR cua ve da bi cancel/reject.
        if (!reg.isConfirmed()) {
            throw new ResourceNotFoundException("This ticket is no longer valid (status: " + reg.getStatus() + ")");
        }

        Event event = eventRepository.findById(reg.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        Partner partner = partnerRepository.findById(reg.getPartnerId()).orElse(null);

        return PublicTicketView.builder()
                .ticketCode(reg.getTicketCode())
                .qrCodeData(reg.getQrCodeData())
                .customerName(reg.getCustomerName())
                .numberOfPeople(reg.getNumberOfPeople())
                .status(reg.getStatus())
                .eventId(event.getId())
                .eventTitle(event.getTitle())
                .eventLocation(event.getLocation())
                .eventStartDate(event.getStartDate())
                .eventEndDate(event.getEndDate())
                .eventCoverImage(event.getCoverImage())
                .partnerName(partner != null ? partner.getName() : null)
                .partnerAddress(partner != null ? partner.getAddress() : null)
                .partnerHotline(partner != null ? partner.getPhone() : null)
                .build();
    }

    @Override
    @Transactional
    public void deleteRegistration(Integer registrationId) {
        EventRegistration reg = findRegistration(registrationId);

        // Neu xoa registration dang CONFIRMED → can decrement counter de tranh drift.
        if (reg.isConfirmed()) {
            Event event = eventRepository.findById(reg.getEventId()).orElse(null);
            if (event != null) {
                int decremented = (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                        - reg.getNumberOfPeople();
                event.setCurrentBookings(Math.max(0, decremented));
                eventRepository.save(event);
            }
        }

        registrationRepository.delete(reg);
    }

    // ===== Helpers =====

    private EventRegistration findRegistration(Integer id) {
        return registrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Registration not found: " + id));
    }

    private void validateName(String name) {
        if (name == null || name.trim().length() < 2) {
            throw new IllegalArgumentException("Name must be at least 2 characters");
        }
    }

    /**
     * Validate phone — chap nhan format VN linh hoat:
     *   - 9-15 digits, co the co + dau, dau cach, dau gach.
     *   - Khong qua strict de tranh false-positive cho visitor.
     */
    private void validatePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Phone is required");
        }
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() < 9 || digits.length() > 15) {
            throw new IllegalArgumentException("Invalid phone number");
        }
    }

    private int clampPeople(Integer numberOfPeople) {
        if (numberOfPeople == null || numberOfPeople < 1) return 1;
        // Cap 10: chong abuse + reflect realistic family size.
        // Neu group lon hon, lien lac qua kenh khac (ctaPhone tren event).
        return Math.min(10, numberOfPeople);
    }

    private String trimMax(String s, int max) {
        if (s == null) return null;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
    }

    // ====================================================================
    // Ticket code generation + Email
    // ====================================================================

    /**
     * Sinh ma "EVT-{eventId}-{5digits}" unique. Retry MAX_TICKET_CODE_RETRIES lan
     * neu trung (xac suat cuc thap voi UUID 5 chu dau).
     *
     * WHY format co eventId?
     *   → Admin debug: nhin ma biet ngay thuoc event nao. Reception scanner detect
     *     prefix "EVT-" de route sang event check-in endpoint (khac voi MoovPass 10-char).
     */
    private String generateUniqueTicketCode(Integer eventId) {
        for (int i = 0; i < MAX_TICKET_CODE_RETRIES; i++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 5).toUpperCase();
            String candidate = "EVT-" + eventId + "-" + suffix;
            if (registrationRepository.findByTicketCode(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new BusinessException("Failed to generate unique ticket code after %d retries"
                .formatted(MAX_TICKET_CODE_RETRIES));
    }

    /**
     * Gui email xac nhan ve — clone pattern guest-order: HTML compact + button
     * "Xem ve" link sang public ticket page.
     *
     * WHY link-based (khong inline QR)?
     *   → Gmail/Outlook scan inline image → render "broken icon", day xuong attachment.
     *     Pattern chuan industry (Klook, Booking, Galaxy): email gon, 1 button → web QR.
     */
    private void sendTicketEmail(EventRegistration reg, Event event) {
        Partner partner = partnerRepository.findById(reg.getPartnerId()).orElse(null);
        String partnerName = partner != null ? partner.getName() : "MoovPark";
        String partnerAddress = partner != null && partner.getAddress() != null ? partner.getAddress() : "—";
        String partnerHotline = partner != null && partner.getPhone() != null ? partner.getPhone() : "—";

        // WHY resolve slug tu ROOT partner (COMPLEX/CENTER), khong dung partner.slug truc tiep?
        //   Event co the duoc tao o zone con (vd "Khu Van Dong" thuoc complex "standard").
        //   Zone con KHONG co slug — chi root partner (COMPLEX/CENTER) co. Neu dung
        //   partner.getSlug() truc tiep tren zone con → null → URL thanh "null.moovpark.com".
        //   resolveCenterId() tra ve root partner id → fetch root → lay slug.
        String partnerSlug = "";
        if (partner != null) {
            Partner rootPartner = (partner.isComplex() || partner.isCenter())
                    ? partner
                    : partnerRepository.findById(partner.resolveCenterId()).orElse(null);
            if (rootPartner != null && rootPartner.getSlug() != null) {
                partnerSlug = rootPartner.getSlug();
            }
        }

        // URL: {scheme}://{slug}.{baseDomain}/events/{eventId}/ticket/{ticketCode}
        String ticketUrl = "%s://%s.%s/events/%d/ticket/%s".formatted(
                tenantScheme, partnerSlug, tenantBaseDomain,
                event.getId(), reg.getTicketCode());

        String eventDateStr = event.getStartDate() != null
                ? event.getStartDate().format(EVENT_DATE_FMT)
                : "—";
        String eventLocation = event.getLocation() != null ? event.getLocation() : partnerAddress;

        String subject = "[%s] - Xác nhận đăng ký sự kiện / Event Confirmation - %s"
                .formatted(partnerName, reg.getTicketCode());

        String html = """
            <div style="max-width:620px; margin:0 auto; font-family:Arial,sans-serif; color:#333; line-height:1.55;">
                <div style="background:#074694; color:white; padding:24px 32px; border-radius:16px 16px 0 0;">
                    <h1 style="margin:0; font-size:22px;">🎉 Xác nhận đăng ký sự kiện thành công</h1>
                    <p style="margin:6px 0 0; opacity:0.85; font-size:14px;">Mã vé: <strong>%s</strong></p>
                </div>

                <div style="padding:28px 32px; background:white; border:1px solid #eee; border-top:none;">
                    <p style="font-size:15px;">Chào bạn <strong>%s</strong>,</p>
                    <p style="font-size:15px;">
                        Cảm ơn bạn đã đăng ký tham gia sự kiện tại <strong>%s</strong>.
                        Đăng ký của bạn đã được xác nhận thành công.
                    </p>

                    <h3 style="margin:22px 0 10px; font-size:15px; color:#074694;">Thông tin sự kiện:</h3>
                    <table style="width:100%%; border-collapse:collapse; font-size:14px;">
                        <tr><td style="padding:8px 0; color:#666; width:160px;">Tên sự kiện</td><td style="padding:8px 0; font-weight:bold;">%s</td></tr>
                        <tr><td style="padding:8px 0; color:#666;">Thời gian</td><td style="padding:8px 0; font-weight:bold;">%s</td></tr>
                        <tr><td style="padding:8px 0; color:#666;">Số người tham gia</td><td style="padding:8px 0; font-weight:bold;">%d người</td></tr>
                        <tr><td style="padding:8px 0; color:#666; vertical-align:top;">Địa điểm</td><td style="padding:8px 0;">%s</td></tr>
                    </table>

                    <h3 style="margin:24px 0 10px; font-size:15px; color:#074694;">Hướng dẫn tham gia:</h3>
                    <ol style="font-size:14px; padding-left:20px; margin:0;">
                        <li style="margin-bottom:8px;">Nhấn vào nút bên dưới để mở <strong>vé sự kiện (mã QR)</strong>.</li>
                        <li style="margin-bottom:8px;">Khi đến sự kiện, vui lòng xuất trình mã QR tại quầy <strong>Lễ tân</strong> để check-in.</li>
                        <li style="margin-bottom:8px;"><strong>Lưu ý:</strong> Vé chỉ có hiệu lực đến hết ngày diễn ra sự kiện. Vui lòng đến đúng giờ để có trải nghiệm tốt nhất.</li>
                    </ol>

                    <div style="text-align:center; margin:28px 0;">
                        <a href="%s" style="display:inline-block; background:#ff924e; color:white; font-weight:bold; font-size:15px; padding:14px 36px; border-radius:12px; text-decoration:none; box-shadow:0 4px 12px rgba(255,146,78,0.3);">
                            📱 Xem vé sự kiện (Mã QR)
                        </a>
                        <p style="margin:12px 0 0; font-size:12px; color:#999;">
                            Hoặc copy đường dẫn:<br>
                            <a href="%s" style="color:#074694; word-break:break-all;">%s</a>
                        </p>
                    </div>

                    <div style="background:#fff8f0; padding:14px 18px; border-radius:10px; border-left:4px solid #ff924e; margin:20px 0;">
                        <p style="margin:0; font-size:13px; color:#666;">
                            Nếu cần hỗ trợ, vui lòng liên hệ hotline: <strong style="color:#074694;">%s</strong>.
                        </p>
                    </div>

                    <p style="font-size:14px; margin-top:20px;">Hẹn gặp bạn tại sự kiện!</p>
                </div>

                <div style="padding:16px 32px; background:#f9f9f9; border-radius:0 0 16px 16px; text-align:center; font-size:12px; color:#999;">
                    <p style="margin:0;">Powered by MoovPark • %s</p>
                </div>
            </div>
        """.formatted(
                reg.getTicketCode(),
                reg.getCustomerName(),
                partnerName,
                event.getTitle(),
                eventDateStr,
                reg.getNumberOfPeople(),
                eventLocation,
                ticketUrl,
                ticketUrl,
                ticketUrl,
                partnerHotline,
                partnerName
        );

        emailService.sendEmail(reg.getCustomerEmail(), subject, html);
        log.info("Sent event ticket email to {} for registration {} (link: {})",
                reg.getCustomerEmail(), reg.getId(), ticketUrl);
    }
}
