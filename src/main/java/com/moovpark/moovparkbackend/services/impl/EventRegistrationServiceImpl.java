package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.PublicTicketView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.TenantPublicUrlResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    // Luật "trang public còn mở" — dùng chung với trang tenant và claim JWT hasWebsite.
    private final com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    private final EventRepository eventRepository;
    private final InvoiceRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final PartnerScopeResolver partnerScopeResolver;
    private final CallerContextService callerContextService;
    private final QRCodeService qrCodeService;
    private final EmailService emailService;

    /**
     * Dung link "View Ticket" trong email:
     * {@code {tenant-base}/events/{eventId}/ticket/{ticketCode}} — domain rieng hay
     * subdomain do resolver quyet, CUNG quy tac voi link ve khach vang lai.
     */
    private final TenantPublicUrlResolver tenantPublicUrlResolver;
    private final com.moovpark.moovparkbackend.utils.PhoneBlindIndex phoneBlindIndex;
    /** Đợt A: snapshot STK nhận vào Invoice lúc duyệt event có giá. */
    private final BankAccountService bankAccountService;
    /** Đợt B: role được "đã nhận tiền" theo finance_settings — chỉ áp khi event có giá. */
    private final FinanceSettingsService financeSettingsService;
    private final RevenueLedgerService revenueLedgerService;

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

        // Sự kiện là tính năng phát sinh từ website (§1.3, Q6): add-on Website hết hạn thì
        // form đăng ký trên trang cũng phải đóng, không chỉ ẩn trang. Đi qua đúng luật dùng
        // chung để không lệch với trang "tạm ngưng" mà khách đang thấy.
        publicWebsitePolicy.requireOpenPublicSiteForNode(event.getPartnerId());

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
    public List<EventRegistration> getPartnerRegistrations(
            User caller, Integer partnerId, String status) {
        List<Integer> scope = resolveRequestedScope(caller, partnerId);

        if (status == null || status.isBlank()) {
            return registrationRepository.findByPartnerIdInOrderByCreatedAtDesc(scope);
        }
        return registrationRepository.findByPartnerIdInAndStatusOrderByCreatedAtDesc(scope, status);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventRegistration> pagePartnerRegistrations(
            User caller, Integer partnerId, String status, String search, Pageable pageable) {
        List<Integer> scope = resolveRequestedScope(caller, partnerId);
        String normalizedStatus = (status == null) ? "" : status.trim();
        String normalizedSearch = (search == null) ? "" : search.trim();
        var phoneTerms = phoneBlindIndex.searchTerms(normalizedSearch);
        return registrationRepository.pageByPartnerScope(scope, normalizedStatus, normalizedSearch,
                phoneTerms.phoneHash(), phoneTerms.phoneTail(),
                com.moovpark.moovparkbackend.utils.IdentityBlindIndex.searchHash(normalizedSearch), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRegistration> getEventRegistrations(User caller, Integer eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found: " + eventId));
        assertPartnerInCallerScope(caller, event.getPartnerId());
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
    public EventRegistration approveRegistration(User caller, Integer registrationId,
            com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest request) {
        EventRegistration reg = findRegistrationInCallerScope(caller, registrationId);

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

        // ===== Đợt A: chứng cứ thanh toán (chỉ khi event có giá) =====
        boolean paid = reg.getAmount() != null && reg.getAmount().signum() > 0;
        InvoicePaymentMethod method = paid ? request.effectiveMethod() : null;
        BankAccount bankSnapshot = null;
        if (paid) {
            financeSettingsService.assertCanConfirmPayments(caller);
            if (!method.isManual()) {
                throw new BusinessException("Payment method " + method + " can only be recorded through the payment gateway.");
            }
            if (method == InvoicePaymentMethod.BANK_TRANSFER) {
                // STK nhận: bắt buộc khi trung tâm có danh sách — staff phải nói tiền vào đâu.
                // Danh sách resolve theo partner sở hữu registration (zone → fallback root).
                var banks = bankAccountService.listActiveForPayment(reg.getPartnerId());
                if (!banks.isEmpty()) {
                    if (request.bankAccountIndex() == null) {
                        throw new BusinessException("Please select the receiving bank account.");
                    }
                    var d = banks.stream()
                            .filter(b -> b.index() == request.bankAccountIndex())
                            .findFirst()
                            .orElseThrow(() -> new BusinessException("Invalid bank account number."));
                    bankSnapshot = new BankAccount(d.bankAccountNumber(), d.bankName(), d.accountHolder(),
                            d.qrCodeUrl(), d.active(), d.bankBin(), d.id());
                }
            }
        }
        PaymentSenderInfo sender = paid
                ? PaymentSenderInfo.of(request.senderName(), request.senderBank(), request.senderAccountLast4(),
                        request.transferredAt(), request.transferRef())
                : null;

        if (Boolean.TRUE.equals(request.invoiceRequested())) {
            reg.setInvoiceRequested(true);
            reg.setCompanyName(request.companyName());
            reg.setTaxCode(request.taxCode());
            reg.setInvoiceAddress(request.invoiceAddress());
            reg.setInvoiceEmail(request.invoiceEmail());
        }

        EventRegistration saved = registrationRepository.save(reg);

        // L5: cùng node đã liệt kê STK ở trên (reg.partnerId); sự kiện miễn phí không có tiền để giữ.
        Integer custodianNodeId = paid
                ? bankAccountService.resolveManualCustodianId(reg.getPartnerId(), method)
                : null;
        createConfirmedInvoice(saved, method, bankSnapshot, sender, caller.getId(), custodianNodeId);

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
    public EventRegistration rejectRegistration(User caller, Integer registrationId, String reason) {
        EventRegistration reg = findRegistrationInCallerScope(caller, registrationId);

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
    public EventRegistration cancelRegistration(User caller, Integer registrationId) {
        EventRegistration reg = findRegistrationInCallerScope(caller, registrationId);
        boolean wasConfirmed = reg.isConfirmed();

        reg.setStatus("CANCELLED");
        EventRegistration saved = registrationRepository.save(reg);

        // Decrement counter chi khi truoc do la CONFIRMED (avoid double-decrement
        // neu admin click cancel 2 lan).
        if (wasConfirmed) {
            rejectInvoice(reg.getId());
            // L3: invoice REJECTED → đảo dòng EVENT_TICKET để ledger khớp invoice CONFIRMED.
            revenueLedgerService.recordEventTicketReversal(reg.getId(), "Event registration cancelled");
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
    public void resendTicketEmail(User caller, Integer registrationId) {
        EventRegistration reg = findRegistrationInCallerScope(caller, registrationId);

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

    /**
     * ROLE-AUDIT Đợt F1 (23/09/2026): trước đây xoá CONFIRMED tự động
     * {@code rejectInvoice} + giảm counter RỒI hard-delete — "tự dọn dẹp" để
     * xoá "thành công" thay vì chặn lại, mất luôn dấu vết registration đã
     * CONFIRMED (có invoice/doanh thu gắn vào). FE cũ hiện nút Xoá cho MỌI
     * status (comment "Always available: Delete"), không có gate client nào.
     *
     * <p>Chặn CONFIRMED, trỏ sang {@code POST /{id}/cancel}
     * ({@link #cancelRegistration}) — soft-cancel đã có sẵn, giảm counter
     * đúng cách, không đụng invoice. PENDING/REJECTED/CANCELLED không có
     * invoice/doanh thu gắn vào — hard-delete vẫn an toàn, giữ nguyên.</p>
     */
    @Override
    @Transactional
    public void deleteRegistration(User caller, Integer registrationId) {
        EventRegistration reg = findRegistrationInCallerScope(caller, registrationId);

        if (reg.isConfirmed()) {
            throw new ForbiddenException(
                    "CONFIRMED registrations cannot be deleted directly — use POST /{id}/cancel for a controlled cancellation.");
        }

        registrationRepository.delete(reg);
    }

    private void createConfirmedInvoice(EventRegistration registration, InvoicePaymentMethod method,
                                        BankAccount bankSnapshot, PaymentSenderInfo sender, Integer confirmedBy,
                                        Integer custodianNodeId) {
        if (invoiceRepository.findByEventRegistrationId(registration.getId()).isPresent()) {
            return;
        }
        java.time.LocalDateTime confirmedAt = registration.getConfirmedAt() != null
                ? registration.getConfirmedAt() : java.time.LocalDateTime.now();
        Invoice invoice = Invoice.builder()
                .eventRegistrationId(registration.getId())
                .partnerId(registration.getPartnerId())
                .custodianNodeId(custodianNodeId)
                .createdAt(confirmedAt)
                .amount(registration.getAmount() != null
                        ? registration.getAmount() : java.math.BigDecimal.ZERO)
                .note("Event registration " + registration.getId())
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(confirmedAt)
                .paymentMethod(method)
                .bankInfoSnapshot(bankSnapshot)
                .sender(sender)
                .confirmedBy(confirmedBy)
                .invoiceRequested(Boolean.TRUE.equals(registration.getInvoiceRequested()))
                .companyName(registration.getCompanyName())
                .taxCode(registration.getTaxCode())
                .invoiceAddress(registration.getInvoiceAddress())
                .invoiceEmail(registration.getInvoiceEmail())
                .build();
        invoiceRepository.save(invoice);
        // L3: cùng transaction với invoice. Sự kiện miễn phí (0đ) được service tự bỏ qua.
        revenueLedgerService.recordEventTicketRevenue(invoice);
    }

    private void rejectInvoice(Integer eventRegistrationId) {
        invoiceRepository.findByEventRegistrationId(eventRegistrationId).ifPresent(invoice -> {
            invoice.setStatus(InvoiceStatus.REJECTED);
            invoiceRepository.save(invoice);
        });
    }

    // ===== Helpers =====

    private EventRegistration findRegistration(Integer id) {
        return registrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Registration not found: " + id));
    }

    /**
     * Scope luôn xuất phát từ principal, không tin partnerId/id do client gửi.
     * Root owner/staff được thao tác self + branch con; branch chỉ được self.
     */
    private List<Integer> callerScope(User caller) {
        Integer callerPartnerId = callerContextService.resolve(caller).partnerId();
        return partnerScopeResolver.resolve(callerPartnerId);
    }

    private List<Integer> resolveRequestedScope(User caller, Integer requestedPartnerId) {
        assertPartnerInCallerScope(caller, requestedPartnerId);
        return partnerScopeResolver.resolve(requestedPartnerId);
    }

    private void assertPartnerInCallerScope(User caller, Integer partnerId) {
        if (partnerId == null || !callerScope(caller).contains(partnerId)) {
            throw new ForbiddenException("You do not have permission to manage this tenant's event registrations.");
        }
    }

    private EventRegistration findRegistrationInCallerScope(User caller, Integer id) {
        EventRegistration registration = findRegistration(id);
        assertPartnerInCallerScope(caller, registration.getPartnerId());
        return registration;
    }

    private void validateName(String name) {
        if (name == null || name.trim().length() < 2) {
            throw new IllegalArgumentException("Name must be at least 2 characters");
        }
    }

    /**
     * Validate phone — chap nhan format linh hoat cho moi nuoc:
     *   - 7-15 digits (Singapore 8, Brunei 7; khop voi form tren website), co the co + dau, dau cach, dau gach.
     *   - Khong qua strict de tranh false-positive cho visitor.
     */
    private void validatePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Phone is required");
        }
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() < 7 || digits.length() > 15) {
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

        // WHY resolve ROOT partner (COMPLEX/CENTER), khong dung partner truc tiep?
        //   Event co the duoc tao o zone con (vd "Khu Van Dong" thuoc complex "standard").
        //   Zone con KHONG co slug (va cung khong co custom domain) — chi root partner
        //   co. Dung zone truc tiep → khong dung duoc URL → link hong.
        //   resolveCenterId() tra ve root partner id → fetch root.
        Partner rootPartner = null;
        if (partner != null) {
            rootPartner = (partner.isComplex() || partner.isCenter())
                    ? partner
                    : partnerRepository.findById(partner.resolveCenterId()).orElse(null);
        }

        // Domain rieng cua tenant (neu ACTIVE) hay subdomain deu do
        // TenantPublicUrlResolver quyet — CUNG quy tac voi link ve khach vang lai,
        // xem javadoc class do.
        String tenantBase = tenantPublicUrlResolver.baseUrl(rootPartner);
        String ticketUrl = tenantBase == null ? null
                : "%s/events/%d/ticket/%s".formatted(tenantBase, event.getId(), reg.getTicketCode());

        String eventDateStr = event.getStartDate() != null
                ? event.getStartDate().format(EVENT_DATE_FMT)
                : "—";
        String eventLocation = event.getLocation() != null ? event.getLocation() : partnerAddress;

        String subject = "[%s] - Event registration confirmed - %s"
                .formatted(partnerName, reg.getTicketCode());

        String body = EmailLayout.p("Hi <strong>" + EmailLayout.esc(reg.getCustomerName()) + "</strong>,")
                + EmailLayout.p("Thank you for registering for an event at <strong>"
                        + EmailLayout.esc(partnerName) + "</strong>. Your registration is confirmed.")
                + EmailLayout.table(
                        "Ticket code", EmailLayout.esc(reg.getTicketCode()),
                        "Event", EmailLayout.esc(event.getTitle()),
                        "Date &amp; time", eventDateStr,
                        "Attendees", String.valueOf(reg.getNumberOfPeople()),
                        "Location", EmailLayout.esc(eventLocation))
                + EmailLayout.h2("How to check in")
                // Khong dung duoc URL (tenant thieu slug/base-domain) → BO HAN nut +
                // link thay vi de chuoi "null" vao email khach. Ma ve da nam trong
                // bang phia tren nen ho van check-in duoc bang ma do.
                + (ticketUrl == null
                        ? EmailLayout.ol(
                                "Show the ticket code above at the reception desk to check in.",
                                "The ticket is only valid through the event date. Please arrive on time "
                                        + "for the best experience.")
                        : EmailLayout.ol(
                                "Tap the button below to open your event ticket (QR code).",
                                "On arrival, show the QR code at the reception desk to check in.",
                                "The ticket is only valid through the event date. Please arrive on time "
                                        + "for the best experience.")
                          + EmailLayout.button(ticketUrl, "View event ticket")
                          + EmailLayout.small("Or copy this link:<br><a href=\"" + ticketUrl
                                + "\" style=\"color:#127BF9;word-break:break-all\">" + ticketUrl + "</a>"))
                + EmailLayout.callout("Need help? Call our hotline: <strong>"
                        + EmailLayout.esc(partnerHotline) + "</strong>.")
                + EmailLayout.p("See you at the event.")
                + EmailLayout.signature();

        emailService.sendEmail(reg.getCustomerEmail(), subject,
                EmailLayout.wrap("Your event registration is confirmed", body));
        log.info("Sent event ticket email to {} for registration {} (link: {})",
                reg.getCustomerEmail(), reg.getId(), ticketUrl);
    }
}
