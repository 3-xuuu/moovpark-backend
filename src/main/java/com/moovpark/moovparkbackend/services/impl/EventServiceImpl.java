package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.EventRequests.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EventService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final RevalidationService revalidationService;
    private final PartnerRepository partnerRepository;
    private final PartnerScopeResolver partnerScopeResolver;
    private final ApplicationEventPublisher eventPublisher;
    private final PlanQuotaValidator quotaValidator;

    /**
     * Resolve sourceLang tu Partner cha → tuong duong cach Tenant resolve.
     * WHY: Event khong co sourceLang rieng — quan ly tap trung o Partner.
     */
    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer eventId, String field, String text, String sourceLang, Integer partnerId) {
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "event", eventId, field, text, sourceLang, partnerId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getPartnerEvents(Integer partnerId) {
        // Aggregate scope: COMPLEX/CENTER admin thay events cua chinh + sub-partners.
        // WHY: cung quy luat voi getPartnerRegistrations va landing public — neu khong
        //      dong bo, eventsMap o admin RegistrationsClient se thieu zone events,
        //      row hien "Event #ID" thay vi title.
        List<Integer> scope = partnerScopeResolver.resolve(partnerId);
        return eventRepository.findByPartnerIdInOrderByCreatedAtDesc(scope);
    }

    @Override
    @Transactional
    public Event createEvent(Integer partnerId, CreateEventRequest request) {
        // Feature gate (plan_limits): Trial khong duoc dung Su kien & Marketing.
        quotaValidator.assertFeatureAllowed(PlanFeature.EVENTS, partnerId);
        // Validation: capacity phai >= 0 va currentBookings <= capacity (neu co).
        validateCapacity(request.capacity(), request.currentBookings());

        Event event = Event.builder()
                .partnerId(partnerId)
                .title(request.title())
                .description(request.description())
                .coverImage(request.coverImage())
                .tag(request.tag())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .location(request.location())
                .ctaText(request.ctaText())
                .ctaPhone(request.ctaPhone())
                .isActive(request.isActive() != null ? request.isActive() : true)
                .capacity(request.capacity())
                .currentBookings(request.currentBookings() != null ? request.currentBookings() : 0)
                .price(request.price())
                .build();
        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(partnerId);
        // Tao moi → fanout dich title + description + ctaText (button label) neu co.
        String srcLang = resolveSourceLang(partnerId);
        publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, partnerId);
        publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang, partnerId);
        publishTranslate(saved.getId(), "ctaText", saved.getCtaText(), srcLang, partnerId);
        publishTranslate(saved.getId(), "tag", saved.getTag(), srcLang, partnerId);
        publishTranslate(saved.getId(), "location", saved.getLocation(), srcLang, partnerId);
        return saved;
    }

    @Override
    @Transactional
    public Event updateEvent(Integer eventId, UpdateEventRequest request) {
        Event event = findEvent(eventId);
        quotaValidator.assertFeatureAllowed(PlanFeature.EVENTS, event.getPartnerId());

        // Track field translatable thay doi → publish sau commit (tranh dich khi user chi sua date).
        boolean titleChanged = false;
        boolean descChanged = false;
        boolean ctaTextChanged = false;
        boolean tagChanged = false;
        boolean locationChanged = false;

        if (request.title() != null) {
            titleChanged = !request.title().equals(event.getTitle());
            event.setTitle(request.title());
        }
        if (request.description() != null) {
            descChanged = !request.description().equals(event.getDescription());
            event.setDescription(request.description());
        }
        if (request.coverImage() != null) event.setCoverImage(request.coverImage());
        if (request.tag() != null) {
            tagChanged = !request.tag().equals(event.getTag());
            event.setTag(request.tag());
        }
        if (request.startDate() != null) event.setStartDate(request.startDate());
        if (request.endDate() != null) event.setEndDate(request.endDate());
        if (request.location() != null) {
            locationChanged = !request.location().equals(event.getLocation());
            event.setLocation(request.location());
        }
        if (request.ctaText() != null) {
            ctaTextChanged = !request.ctaText().equals(event.getCtaText());
            event.setCtaText(request.ctaText());
        }
        if (request.ctaPhone() != null) event.setCtaPhone(request.ctaPhone());
        if (request.isActive() != null) event.setActive(request.isActive());

        // Capacity / currentBookings — validate consistency truoc khi apply.
        // WHY validate sau khi merge field khac? Vi user co the chi update 1 trong 2.
        Integer newCapacity = request.capacity() != null ? request.capacity() : event.getCapacity();
        Integer newBookings = request.currentBookings() != null ? request.currentBookings() : event.getCurrentBookings();
        validateCapacity(newCapacity, newBookings);
        if (request.capacity() != null) event.setCapacity(request.capacity());
        if (request.currentBookings() != null) event.setCurrentBookings(request.currentBookings());

        // WHY check explicit (request.price() != null) thay vi field-spread:
        //   PATCH semantic — neu client KHONG gui field price thi giu nguyen, neu gui null
        //   thi rest API se khong xuat hien (jackson skip null). Khong gop voi other field
        //   vi cu gui null = "reset to null" la moi lan PATCH se overwrite mat.
        //   Tradeoff: hien tai client khong reset duoc ve null qua API — phai goi delete
        //   roi recreate. Edge case it dung -> acceptable.
        if (request.price() != null) event.setPrice(request.price());

        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(saved.getPartnerId());

        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (titleChanged) publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang, saved.getPartnerId());
        if (descChanged) publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang, saved.getPartnerId());
        if (ctaTextChanged) publishTranslate(saved.getId(), "ctaText", saved.getCtaText(), srcLang, saved.getPartnerId());
        if (tagChanged) publishTranslate(saved.getId(), "tag", saved.getTag(), srcLang, saved.getPartnerId());
        if (locationChanged) publishTranslate(saved.getId(), "location", saved.getLocation(), srcLang, saved.getPartnerId());

        return saved;
    }

    @Override
    @Transactional
    public void deleteEvent(Integer eventId) {
        Event event = findEvent(eventId);
        Integer partnerId = event.getPartnerId();
        eventRepository.delete(event);
        revalidationService.invalidateByPartnerId(partnerId);
    }

    @Override
    @Transactional
    public void toggleActive(Integer eventId) {
        Event event = findEvent(eventId);
        // Downgrade-safe: vẫn cho tắt event cũ, chỉ chặn chiều kích hoạt.
        if (!event.isActive()) {
            quotaValidator.assertFeatureAllowed(PlanFeature.EVENTS, event.getPartnerId());
        }
        event.setActive(!event.isActive());
        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(saved.getPartnerId());
    }

    private Event findEvent(Integer id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }

    /**
     * Validate capacity & currentBookings consistency.
     *
     * WHY tach method?
     *   → Dung chung cho create + update. Tranh duplicate logic, dam bao DRY.
     *
     * Rules:
     *   - capacity null = unlimited → khong validate
     *   - capacity < 0 → loi (khong cho phep am)
     *   - currentBookings < 0 → loi (DB CHECK constraint cung guard nhung fail-fast o app layer)
     *   - currentBookings > capacity → loi (khong cho phep over-book qua admin panel)
     */
    private void validateCapacity(Integer capacity, Integer currentBookings) {
        if (capacity != null && capacity < 0) {
            throw new IllegalArgumentException("Capacity must be >= 0");
        }
        if (currentBookings != null && currentBookings < 0) {
            throw new IllegalArgumentException("Current bookings must be >= 0");
        }
        if (capacity != null && currentBookings != null && currentBookings > capacity) {
            throw new IllegalArgumentException(
                    "Current bookings (" + currentBookings + ") cannot exceed capacity (" + capacity + ")");
        }
    }
}
