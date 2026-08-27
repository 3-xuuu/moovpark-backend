package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInDashboard;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInResult;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.CheckInRow;
import com.moovpark.moovparkbackend.dto.response.EventRegistrationResponses.EventScanHistoryRow;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.services.EventCheckInService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Implementation EventCheckInService.
 *
 * <p><b>Concurrency:</b> Method {@link #scan} dung Isolation.SERIALIZABLE giong
 * MoovPassServiceImpl.checkIn — chong race condition khi 2 staff cung quet 1 ma
 * trong cung tic-tac (vd gia dinh tach lam 2 quay).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventCheckInServiceImpl implements EventCheckInService {

    private final EventRegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final CallerContextService callerContextService;

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CheckInResult scan(String ticketCode, Integer count, User caller) {
        if (ticketCode == null || ticketCode.isBlank()) {
            return failure("Invalid ticket code.", null);
        }

        EventRegistration reg = registrationRepository.findByTicketCode(ticketCode.trim()).orElse(null);
        if (reg == null) {
            return failure("Ticket not found: " + ticketCode, ticketCode);
        }
        var context = callerContextService.resolve(caller);
        if (!callerContextService.ownsNode(context, reg.getPartnerId())) {
            throw new ForbiddenException("Cannot scan an event ticket from another tenant.");
        }

        // Status guard
        if (!reg.isConfirmed()) {
            return failure("Ticket is not valid (status: " + reg.getStatus() + ")", ticketCode);
        }

        // Event guard
        Event event = eventRepository.findById(reg.getEventId()).orElse(null);
        if (event == null) {
            return failure("Event no longer exists.", ticketCode);
        }
        if (!event.isActive()) {
            return failure("This event has been disabled by the organizer.", ticketCode);
        }
        if (event.isExpired()) {
            return failure("This event ended on " + event.getEndDate().toLocalDate()
                    + ". Ticket no longer valid.", ticketCode);
        }

        // WHY: chan check-in truoc ngay event (chong vao truoc giua lich).
        // Cho phep check-in tu 00:00 ngay startDate.
        LocalDate today = LocalDateTime.now(ZoneOffset.UTC).plusHours(7).toLocalDate();
        LocalDate eventStart = event.getStartDate() != null ? event.getStartDate().toLocalDate() : today;
        if (today.isBefore(eventStart)) {
            return failure("This event has not started yet. Starts on " + eventStart, ticketCode);
        }

        // ===== Tinh count thuc te =====
        int alreadyIn = reg.getCheckedInCount() == null ? 0 : reg.getCheckedInCount();
        int totalAllowed = reg.getNumberOfPeople() == null ? 1 : reg.getNumberOfPeople();
        int remaining = Math.max(0, totalAllowed - alreadyIn);

        if (remaining <= 0) {
            return failure("All %d guests already checked in.".formatted(totalAllowed), ticketCode);
        }

        // WHY: default = remaining → 1 click "let everyone in". Staff co the override neu nhom tach le.
        int toCheckIn = (count == null || count <= 0) ? remaining : count;
        if (toCheckIn > remaining) {
            return failure("Cannot check in %d guests — only %d remaining (registered %d)."
                    .formatted(toCheckIn, remaining, totalAllowed), ticketCode);
        }

        // ===== Apply check-in =====
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).plusHours(7);
        if (reg.getCheckedInAt() == null) {
            reg.setCheckedInAt(now);
        }
        reg.setCheckedInCount(alreadyIn + toCheckIn);
        registrationRepository.save(reg);

        log.info("Check-in event ticket {} by staff {} — let in {}/{} (total {} now)",
                ticketCode, context.staffId(), toCheckIn, totalAllowed, alreadyIn + toCheckIn);

        return CheckInResult.builder()
                .success(true)
                .message("Check-in successful. Welcome %s!".formatted(reg.getCustomerName()))
                .ticketCode(ticketCode)
                .customerName(reg.getCustomerName())
                .customerPhone(reg.getCustomerPhone())
                .eventTitle(event.getTitle())
                .numberOfPeople(totalAllowed)
                .alreadyCheckedIn(alreadyIn)
                .checkedInNow(toCheckIn)
                .remaining(remaining - toCheckIn)
                .checkedInAt(reg.getCheckedInAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CheckInDashboard getEventDashboard(Integer eventId, User caller) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found: " + eventId));
        var context = callerContextService.resolve(caller);
        if (!callerContextService.ownsNode(context, event.getPartnerId())) {
            throw new ForbiddenException("Cannot view another tenant's event dashboard.");
        }

        // Load CONFIRMED only — PENDING/REJECTED khong lien quan check-in.
        List<EventRegistration> regs = registrationRepository
                .findByEventIdAndStatusOrderByCheckedInAtDesc(eventId, "CONFIRMED");

        int totalConfirmed = regs.stream()
                .mapToInt(r -> r.getNumberOfPeople() == null ? 0 : r.getNumberOfPeople())
                .sum();
        int totalCheckedIn = regs.stream()
                .mapToInt(r -> r.getCheckedInCount() == null ? 0 : r.getCheckedInCount())
                .sum();
        int totalArrived = (int) regs.stream().filter(r -> r.getCheckedInAt() != null).count();

        List<CheckInRow> rows = regs.stream()
                .map(r -> CheckInRow.builder()
                        .registrationId(r.getId())
                        .customerName(r.getCustomerName())
                        .customerPhone(r.getCustomerPhone())
                        .numberOfPeople(r.getNumberOfPeople())
                        .checkedInCount(r.getCheckedInCount())
                        .status(r.getStatus())
                        .checkedInAt(r.getCheckedInAt())
                        .ticketCode(r.getTicketCode())
                        .build())
                .toList();

        return CheckInDashboard.builder()
                .eventId(event.getId())
                .eventTitle(event.getTitle())
                .eventStartDate(event.getStartDate())
                .eventEndDate(event.getEndDate())
                .expired(event.isExpired())
                .totalConfirmed(totalConfirmed)
                .totalCheckedIn(totalCheckedIn)
                .totalRegistrations(regs.size())
                .totalArrived(totalArrived)
                .rows(rows)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EventScanHistoryRow> getCheckInHistory(
            Integer partnerId, LocalDate fromDate, LocalDate toDate, Pageable pageable, User caller) {

        var context = callerContextService.resolve(caller);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Cannot view another tenant's event scan history.");
        }

        // WHY default 7 ngày — đồng nhất với MoovPass scan history.
        if (toDate == null) toDate = LocalDate.now();
        if (fromDate == null) fromDate = toDate.minusDays(7);

        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atTime(LocalTime.MAX);

        return registrationRepository
                .findCheckInHistory(partnerId, from, to, pageable)
                .map(r -> new EventScanHistoryRow(
                        r.getId(),
                        r.getTicketCode(),
                        r.getCustomerName(),
                        r.getCustomerPhone(),
                        r.getNumberOfPeople(),
                        r.getCheckedInCount(),
                        r.getCheckedInAt(),
                        r.getEventId(),
                        r.getEvent() != null ? r.getEvent().getTitle() : null,
                        r.getPartnerId()));
    }

    // ──────────────────── Helpers ────────────────────

    private CheckInResult failure(String message, String ticketCode) {
        return CheckInResult.builder()
                .success(false)
                .message(message)
                .ticketCode(ticketCode)
                .build();
    }
}
