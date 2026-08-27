package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EventRequests.*;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.repositories.EventRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// [D] Quản lý event = staff. Bản đọc public cho website/app ở /api/public/events/*.
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
@Tag(name = "Events", description = "Marketing Events and Celebrations Management")
public class EventController {

    private final EventService eventService;
    private final EventRepository eventRepository;
    private final CallerContextService callerContextService;

    @Operation(summary = "Get all events for a partner")
    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<List<Event>> getEvents(@RequestParam(required = false) Integer partnerId,
                                                 @AuthenticationPrincipal User user) {
        if (partnerId == null || partnerId == 0) {
            return ResponseEntity.ok(List.of());
        }
        requirePartnerInScope(user, partnerId);
        return ResponseEntity.ok(eventService.getPartnerEvents(partnerId));
    }

    @Operation(summary = "Create a new event")
    @PostMapping
    public ResponseEntity<Event> createEvent(
            @RequestParam(required = false) Integer partnerId,
            @Valid @RequestBody CreateEventRequest request,
            @AuthenticationPrincipal User user) {
        if (partnerId == null || partnerId == 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        requirePartnerInScope(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventService.createEvent(partnerId, request));
    }

    @Operation(summary = "Update an event")
    @PutMapping("/{id}")
    public ResponseEntity<Event> updateEvent(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateEventRequest request,
            @AuthenticationPrincipal User user) {
        requireEventInScope(user, id);
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @Operation(summary = "Delete an event")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable Integer id,
                                            @AuthenticationPrincipal User user) {
        requireEventInScope(user, id);
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Toggle event active status")
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<Void> toggleActive(@PathVariable Integer id,
                                             @AuthenticationPrincipal User user) {
        requireEventInScope(user, id);
        eventService.toggleActive(id);
        return ResponseEntity.noContent().build();
    }

    private void requireEventInScope(User user, Integer eventId) {
        Integer partnerId = eventRepository.findById(eventId)
                .map(Event::getPartnerId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Event not found: " + eventId));
        requirePartnerInScope(user, partnerId);
    }

    private void requirePartnerInScope(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Event is outside your tenant scope.");
        }
    }
}
