package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.EventRequests.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EventService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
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
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Resolve sourceLang tu Partner cha → tuong duong cach Tenant resolve.
     * WHY: Event khong co sourceLang rieng — quan ly tap trung o Partner.
     */
    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer eventId, String field, String text, String sourceLang) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "event", eventId, field, text, sourceLang));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getPartnerEvents(Integer partnerId) {
        return eventRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);
    }

    @Override
    @Transactional
    public Event createEvent(Integer partnerId, CreateEventRequest request) {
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
                .build();
        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(partnerId);
        // Tao moi → fanout dich title + description neu co.
        String srcLang = resolveSourceLang(partnerId);
        publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang);
        publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang);
        return saved;
    }

    @Override
    @Transactional
    public Event updateEvent(Integer eventId, UpdateEventRequest request) {
        Event event = findEvent(eventId);

        // Track field translatable thay doi → publish sau commit (tranh dich khi user chi sua date).
        boolean titleChanged = false;
        boolean descChanged = false;

        if (request.title() != null) {
            titleChanged = !request.title().equals(event.getTitle()) && !request.title().isBlank();
            event.setTitle(request.title());
        }
        if (request.description() != null) {
            descChanged = !request.description().equals(event.getDescription()) && !request.description().isBlank();
            event.setDescription(request.description());
        }
        if (request.coverImage() != null) event.setCoverImage(request.coverImage());
        if (request.tag() != null) event.setTag(request.tag());
        if (request.startDate() != null) event.setStartDate(request.startDate());
        if (request.endDate() != null) event.setEndDate(request.endDate());
        if (request.location() != null) event.setLocation(request.location());
        if (request.ctaText() != null) event.setCtaText(request.ctaText());
        if (request.ctaPhone() != null) event.setCtaPhone(request.ctaPhone());
        if (request.isActive() != null) event.setActive(request.isActive());

        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(saved.getPartnerId());

        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (titleChanged) publishTranslate(saved.getId(), "title", saved.getTitle(), srcLang);
        if (descChanged) publishTranslate(saved.getId(), "description", saved.getDescription(), srcLang);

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
        event.setActive(!event.isActive());
        Event saved = eventRepository.save(event);
        revalidationService.invalidateByPartnerId(saved.getPartnerId());
    }

    private Event findEvent(Integer id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with id: " + id));
    }
}
