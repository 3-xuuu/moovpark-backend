package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EventRequests.*;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.services.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// [D] Quản lý event = staff. Bản đọc public cho website/app ở /api/public/events/*.
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
@Tag(name = "Events", description = "Marketing Events and Celebrations Management")
public class EventController {

    private final EventService eventService;

    @Operation(summary = "Get all events for a partner")
    @GetMapping
    public ResponseEntity<List<Event>> getEvents(@RequestParam(required = false) Integer partnerId) {
        if (partnerId == null || partnerId == 0) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(eventService.getPartnerEvents(partnerId));
    }

    @Operation(summary = "Create a new event")
    @PostMapping
    public ResponseEntity<Event> createEvent(
            @RequestParam(required = false) Integer partnerId,
            @Valid @RequestBody CreateEventRequest request) {
        if (partnerId == null || partnerId == 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(eventService.createEvent(partnerId, request));
    }

    @Operation(summary = "Update an event")
    @PutMapping("/{id}")
    public ResponseEntity<Event> updateEvent(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateEventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @Operation(summary = "Delete an event")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable Integer id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Toggle event active status")
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<Void> toggleActive(@PathVariable Integer id) {
        eventService.toggleActive(id);
        return ResponseEntity.noContent().build();
    }
}
