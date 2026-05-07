package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EventRegistrationServiceImpl implements EventRegistrationService {

    private final EventRegistrationRepository registrationRepository;
    private final EventRepository eventRepository;
    private final PartnerScopeResolver partnerScopeResolver;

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

    @Override
    @Transactional
    public EventRegistration approveRegistration(Integer registrationId) {
        EventRegistration reg = findRegistration(registrationId);

        if (!reg.isPending()) {
            throw new IllegalStateException(
                    "Only PENDING registrations can be approved. Current status: " + reg.getStatus());
        }

        // Hard capacity check tai approve time — admin can hieu ro neu over-book.
        Event event = eventRepository.findById(reg.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        if (event.getCapacity() != null) {
            int newCount = (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                    + reg.getNumberOfPeople();
            if (newCount > event.getCapacity()) {
                throw new IllegalStateException(
                        "Approving would exceed capacity (" + newCount + "/" + event.getCapacity()
                                + "). Reject some pending registrations or increase capacity first.");
            }
        }

        // Atomic: update status + increment counter.
        reg.setStatus("CONFIRMED");
        reg.setRejectionReason(null);
        EventRegistration saved = registrationRepository.save(reg);

        event.setCurrentBookings(
                (event.getCurrentBookings() == null ? 0 : event.getCurrentBookings())
                        + reg.getNumberOfPeople());
        eventRepository.save(event);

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
}
